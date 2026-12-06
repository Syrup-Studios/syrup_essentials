package net.syrupstudios.syrupessentials.util;

import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.nbt.SyrupSnbt;
import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import net.syrupstudios.syrupessentials.data.MuteEntry;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.data.WorldData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class DataManager {
    private static final String MOD_PATH = "syrup_essential_data";
    private static final String WORLD_PATH = "world_data";
    private static final String PLAYER_PATH = "player_data";
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");
    private static final Map<UUID, PlayerData> PLAYERS = new HashMap<>();
    private static final Set<UUID> VALIDATED_PLAYERS = new HashSet<>();
    /** Players whose save file could not be read. Their data is kept in memory but never written. */
    private static final Set<UUID> UNREADABLE_PLAYERS = new HashSet<>();
    private static WorldData WORLD_DATA;
    private static DataManager INSTANCE;
    private static long currentTick;
    private static boolean worldSavingEnabled;

    private final SyrupServer server;
    private final Path worldDataDirectory;
    private final Path playerDataDirectory;

    public DataManager(SyrupServer server) {
        PLAYERS.clear();
        VALIDATED_PLAYERS.clear();
        UNREADABLE_PLAYERS.clear();
        WORLD_DATA = null;
        currentTick = 0;
        worldSavingEnabled = false;
        INSTANCE = this;
        this.server = server;
        Path dataDirectory = server.worldDirectory().resolve(MOD_PATH);
        this.worldDataDirectory = dataDirectory.resolve(WORLD_PATH);
        this.playerDataDirectory = dataDirectory.resolve(PLAYER_PATH);
        createDirectory(dataDirectory);
        createDirectory(worldDataDirectory);
        createDirectory(playerDataDirectory);
    }

    private static void createDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
        } catch (IOException e) {
            LOGGER.error("Unable to create data directory {}", directory, e);
        }
    }

    public void loadPlayer(SyrupPlayer player) {
        loadPlayer(player.uuid(), player.name());
    }

    public void loadPlayer(UUID playerId) {
        loadPlayer(server.player(playerId).orElseThrow());
    }

    private void loadPlayer(UUID playerId, String name) {
        Path path = playerDataDirectory.resolve(playerId + ".snbt");
        VALIDATED_PLAYERS.remove(playerId);
        if (Files.exists(path)) {
            try {
                PlayerData playerData = PlayerData.read(SyrupSnbt.parse(Files.readString(path)));
                if (!playerId.equals(playerData.getPlayerId())) {
                    LOGGER.warn("Player file {} holds UUID {}. Saving is disabled for this player until the file is fixed.",
                            path.getFileName(), playerData.getPlayerId());
                    UNREADABLE_PLAYERS.add(playerId);
                    PLAYERS.put(playerId, new PlayerData(playerId, name));
                    return;
                }
                UNREADABLE_PLAYERS.remove(playerId);
                PLAYERS.put(playerId, playerData);
                VALIDATED_PLAYERS.add(playerId);
            } catch (Exception e) {
                LOGGER.error("Error while reading player data. Saving is disabled for this player until the file is fixed.", e);
                UNREADABLE_PLAYERS.add(playerId);
                PLAYERS.put(playerId, new PlayerData(playerId, name));
            }
        } else {
            PlayerData playerData = new PlayerData(playerId, name);
            UNREADABLE_PLAYERS.remove(playerId);
            PLAYERS.put(playerId, playerData);
            playerData.triggerUpdate();
            savePlayer(playerData);
        }
    }

    public void loadWorld() {
        Path path = worldDataDirectory.resolve(server.levelName() + ".snbt");
        if (Files.exists(path)) {
            try {
                WORLD_DATA = WorldData.read(SyrupSnbt.parse(Files.readString(path)));
                worldSavingEnabled = true;
            } catch (Exception e) {
                WORLD_DATA = null;
                worldSavingEnabled = false;
                LOGGER.error("Error while reading world data: {}", e.toString());
            }
        } else {
            WORLD_DATA = new WorldData(server.levelName());
            worldSavingEnabled = true;
            WORLD_DATA.triggerUpdate();
            saveWorld();
        }
    }

    public void savePlayer(PlayerData playerData) {
        UUID playerId = playerData.getPlayerId();
        if (UNREADABLE_PLAYERS.contains(playerId)) {
            return;
        }
        boolean homeUpdate = playerData.checkForHomeUpdates();
        if (playerData.isUpdate() || homeUpdate) {
            Path playerFile = playerDataDirectory.resolve(playerId + ".snbt");
            SyrupCompound base = null;
            try {
                if (Files.exists(playerFile)) {
                    base = SyrupSnbt.parse(Files.readString(playerFile));
                    PlayerData saved = PlayerData.read(base);
                    if (!playerId.equals(saved.getPlayerId())) {
                        LOGGER.warn("Player file {} holds UUID {}. The file is not overwritten.",
                                playerFile.getFileName(), saved.getPlayerId());
                        return;
                    }
                }
            } catch (Exception e) {
                LOGGER.warn("Could not read player file {}. The file is not overwritten.", playerFile, e);
                return;
            }
            try {
                writeAtomically(playerFile, SyrupSnbt.write(base == null ? playerData.toCompound() : playerData.toCompound(base), true));
                LOGGER.info("Saved Player File for {}", playerData.getPlayerName());
                playerData.clearUpdate();
            } catch (Exception e) {
                LOGGER.error("Error saving player", e);
            }
        }
    }

    public boolean saveWorld() {
        if (!worldSavingEnabled || WORLD_DATA == null) {
            return false;
        }
        if (WORLD_DATA.isUpdate()) {
            Path worldFile = worldDataDirectory.resolve(server.levelName() + ".snbt");
            try {
                writeAtomically(worldFile, SyrupSnbt.write(WORLD_DATA.toCompound(), true));
                LOGGER.info("Saved world file to {}", worldFile);
                WORLD_DATA.clearUpdate();
                return true;
            } catch (Exception e) {
                WORLD_DATA.triggerUpdate();
                LOGGER.error("Error saving world", e);
                return false;
            }
        }
        return true;
    }

    /** Writes the text to a temporary file in the same directory, then moves it over the target. */
    private static void writeAtomically(Path target, String text) throws IOException {
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile(target.getParent(), target.getFileName().toString(), ".tmp");
            Files.writeString(tempFile, text);
            try {
                Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                    // The temporary file is removed on the next save attempt or by the operating system.
                }
            }
        }
    }

    public void savePlayers() {
        LOGGER.info("Saving all player data..");
        for (SyrupPlayer player : server.onlinePlayers()) {
            PlayerData playerData = PLAYERS.get(player.uuid());
            if (playerData != null) {
                savePlayer(playerData);
            }
        }
        LOGGER.info("All player data saved.");
    }

    public static Optional<PlayerData> getOrCreatePlayer(SyrupServer server, UUID playerId) {
        if (UNREADABLE_PLAYERS.contains(playerId)) {
            return server.player(playerId).flatMap(DataManager::getOrCreatePlayer);
        }
        PlayerData existing = PLAYERS.get(playerId);
        if (existing != null) {
            return Optional.of(existing);
        }
        return server.player(playerId).flatMap(player -> getOrCreatePlayer(player));
    }

    public static Optional<PlayerData> getOrCreatePlayer(SyrupPlayer player) {
        if (player == null) {
            return Optional.empty();
        }
        PlayerData existing = PLAYERS.get(player.uuid());
        if (existing != null) {
            return Optional.of(existing);
        }
        Path path = player.server().worldDirectory()
                .resolve(MOD_PATH).resolve(PLAYER_PATH).resolve(player.uuid() + ".snbt");
        if (Files.exists(path)) {
            if (INSTANCE == null) {
                return Optional.empty();
            }
            INSTANCE.loadPlayer(player);
            return Optional.ofNullable(PLAYERS.get(player.uuid()));
        }
        PlayerData playerData = new PlayerData(player.uuid(), player.name());
        PLAYERS.put(player.uuid(), playerData);
        return Optional.of(playerData);
    }

    /** Returns the player data from memory, or reads the save file of a player who is offline. */
    public static Optional<PlayerData> getSavedPlayerData(SyrupServer server, UUID playerId) {
        if (UNREADABLE_PLAYERS.contains(playerId)) {
            return Optional.empty();
        }
        PlayerData inMemory = PLAYERS.get(playerId);
        if (inMemory != null && VALIDATED_PLAYERS.contains(playerId)) {
            return Optional.of(inMemory);
        }
        Path path = server.worldDirectory()
                .resolve(MOD_PATH).resolve(PLAYER_PATH).resolve(playerId + ".snbt");
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            PlayerData playerData = PlayerData.read(SyrupSnbt.parse(Files.readString(path)));
            if (!playerId.equals(playerData.getPlayerId())) {
                LOGGER.warn("Player file {} holds UUID {}. The file is ignored.",
                        path.getFileName(), playerData.getPlayerId());
                return Optional.empty();
            }
            return Optional.of(playerData);
        } catch (Exception e) {
            LOGGER.warn("Could not read saved player data for {}", playerId, e);
            return Optional.empty();
        }
    }

    /** Persists a player data instance immediately via the active data manager. */
    public static boolean savePlayerData(PlayerData playerData) {
        DataManager manager = INSTANCE;
        if (manager == null || UNREADABLE_PLAYERS.contains(playerData.getPlayerId())) {
            return false;
        }
        manager.savePlayer(playerData);
        return !playerData.isUpdate() && !playerData.checkForHomeUpdates();
    }

    public static Optional<WorldData> getOrCreateWorld(SyrupServer server) {
        return Optional.of(Objects.requireNonNullElseGet(WORLD_DATA, () -> new WorldData(server.levelName())));
    }

    /** Queues a pending offline teleport atomically in world data. */
    public static boolean setPendingTeleport(SyrupServer server, UUID playerId, SyrupLocation target) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<SyrupLocation> previous = worldData.getPendingTeleport(playerId);
        worldData.setPendingTeleport(playerId, target);
        if (INSTANCE != null && INSTANCE.saveWorld()) {
            return true;
        }
        if (previous.isPresent()) {
            worldData.setPendingTeleport(playerId, previous.get());
        } else {
            worldData.clearPendingTeleport(playerId);
        }
        return false;
    }

    /** Returns the queued offline teleport for {@code playerId}, if any. */
    public static Optional<SyrupLocation> getPendingTeleport(UUID playerId) {
        return Optional.ofNullable(WORLD_DATA).flatMap(worldData -> worldData.getPendingTeleport(playerId));
    }

    /** Clears a queued offline teleport atomically from world data. */
    public static boolean clearPendingTeleport(SyrupServer server, UUID playerId) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<SyrupLocation> previous = worldData.getPendingTeleport(playerId);
        if (previous.isEmpty()) {
            return false;
        }
        worldData.clearPendingTeleport(playerId);
        if (INSTANCE != null && INSTANCE.saveWorld()) {
            return true;
        }
        worldData.setPendingTeleport(playerId, previous.get());
        return false;
    }

    /** Saves a mute entry atomically to world data and updates cached player data if loaded. */
    public static boolean setMute(SyrupServer server, UUID playerId, MuteEntry entry) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<MuteEntry> previous = worldData.getMute(playerId);
        worldData.setMute(playerId, entry);
        if (INSTANCE != null && INSTANCE.saveWorld()) {
            PlayerData data = PLAYERS.get(playerId);
            if (data != null) {
                data.updateMuted(true);
            }
            return true;
        }
        if (previous.isPresent()) {
            worldData.setMute(playerId, previous.get());
        } else {
            worldData.clearMute(playerId);
        }
        return false;
    }

    /** Returns the stored mute entry for {@code playerId}, if any. */
    public static Optional<MuteEntry> getMute(UUID playerId) {
        return Optional.ofNullable(WORLD_DATA).flatMap(worldData -> worldData.getMute(playerId));
    }

    /** Removes a mute entry atomically from world data and clears cached player flag if loaded. */
    public static boolean clearMute(SyrupServer server, UUID playerId) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<MuteEntry> previous = worldData.getMute(playerId);
        if (previous.isEmpty()) {
            return false;
        }
        worldData.clearMute(playerId);
        if (INSTANCE != null && INSTANCE.saveWorld()) {
            PlayerData data = PLAYERS.get(playerId);
            if (data != null) {
                data.updateMuted(false);
            }
            return true;
        }
        worldData.setMute(playerId, previous.get());
        return false;
    }

    /** Returns all stored mute entries keyed by parsed player UUID. */
    public static Map<UUID, MuteEntry> getAllMutes() {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return Map.of();
        }
        Map<UUID, MuteEntry> result = new LinkedHashMap<>();
        for (Map.Entry<String, MuteEntry> entry : worldData.getMutesSnapshot().entrySet()) {
            try {
                result.put(UUID.fromString(entry.getKey()), entry.getValue());
            } catch (IllegalArgumentException ignored) {
                LOGGER.warn("Skipping malformed mute UUID key: {}", entry.getKey());
            }
        }
        return result;
    }

    public void onServerTick(long autosaveIntervalTicks) {
        currentTick++;
        if (autosaveIntervalTicks > 0 && currentTick % autosaveIntervalTicks == 0) {
            savePlayers();
            saveWorld();
        }
    }

    public void flush() {
        WORLD_DATA = null;
        INSTANCE = null;
        PLAYERS.clear();
        VALIDATED_PLAYERS.clear();
        UNREADABLE_PLAYERS.clear();
        currentTick = 0;
        worldSavingEnabled = false;
    }
}
