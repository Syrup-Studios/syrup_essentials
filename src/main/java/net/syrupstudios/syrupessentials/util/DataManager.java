package net.syrupstudios.syrupessentials.util;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import net.syrupstudios.syruplibrary.nbt.SyrupSnbt;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.MuteEntry;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.data.WorldData;
import net.syrupstudios.syruplibrary.teleport.TeleportTarget;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.io.File;
import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public class DataManager {
    private static final String MOD_PATH = "syrup_essential_data";
    private static final String WORLD_PATH = "world_data";
    private static final String PLAYER_PATH = "player_data";
    private final File dataDirectory;
    private final File worldDirectory;
    private final File playerDirectory;
    private static final Logger LOGGER = LogUtils.getLogger();
    private final MinecraftServer minecraftServer;
    private static final Map<UUID, PlayerData> PLAYERS = new HashMap<>();
    private static WorldData WORLD_DATA;
    private static DataManager INSTANCE;
    private static long currentTick;

    public DataManager(MinecraftServer server) {
        INSTANCE = this;
        this.dataDirectory = server.getWorldPath(LevelResource.ROOT).resolve(MOD_PATH).toFile();
        this.worldDirectory = dataDirectory.toPath().resolve(WORLD_PATH).toFile();
        this.playerDirectory = dataDirectory.toPath().resolve(PLAYER_PATH).toFile();
        this.minecraftServer = server;
        
        mkDirsIfNotExisting(dataDirectory);
        mkDirsIfNotExisting(worldDirectory);
        mkDirsIfNotExisting(playerDirectory);
    }

    private void mkDirsIfNotExisting(File file) {
        if(!file.exists()){
            file.mkdirs();
        }
    }

    public void loadPlayer(ServerPlayer player) {
        loadPlayer(player.getUUID(), getOrCreatePlayer(player).orElseThrow());
    }

    public void loadPlayer(UUID playerUUID){
        PlayerData playerData = getOrCreatePlayer(minecraftServer, playerUUID).orElseThrow();
        loadPlayer(playerUUID, playerData);
    }

    private void loadPlayer(UUID playerUUID, PlayerData playerData) {
        Path path = playerDirectory.toPath().resolve(playerUUID + ".snbt");
        if (Files.exists(path)) {
            try {
                playerData.readNbt(SyrupSnbt.parseCompound(Files.readString(path)));
                PLAYERS.put(playerUUID, playerData);
            } catch (Exception e) {
                LOGGER.error("Error while reading player data", e);
            }
        } else {
            try {
                Files.createFile(path);
                PLAYERS.put(playerUUID, playerData);
                playerData.triggerUpdate();
                savePlayer(playerData);
            } catch (Exception e) {
                LOGGER.error("Error while creating player data", e);
            }
        }
    }

    public void loadWorld(MinecraftServer minecraftServer){
        Path path = worldDirectory.toPath().resolve(minecraftServer.getWorldData().getLevelName() + ".snbt");
        WorldData worldData = getOrCreateWorld(minecraftServer).orElseThrow();
        if(Files.exists(path)){
            try {
                worldData.readNbt(SyrupSnbt.parseCompound(Files.readString(path)));
                WORLD_DATA = worldData;
            } catch (Exception e) {
                LOGGER.error("Error while reading world data: {}", e.toString());
            }
        }
        else {
            try {
                Files.createFile(path);
                WORLD_DATA = worldData;
                WORLD_DATA.triggerUpdate();
                saveWorld(minecraftServer);
            } catch (Exception e) {
                LOGGER.error("Error while creating world data: {}", e.toString());
            }
        }
    }

    public void savePlayer(PlayerData playerData) {
        boolean homeUpdate = playerData.checkForHomeUpdates();
        if(playerData.isUpdate() || homeUpdate){
            Path playerFile = playerDirectory.toPath().resolve(playerData.getPlayerId()+".snbt");
            try{
                Files.writeString(playerFile, SyrupSnbt.format(playerData.writeNbt()));
                LOGGER.info("Saved Player File for {}", playerData.getPlayerName());
                playerData.clearUpdate();
            } catch (Exception e) {
                LOGGER.error("Error saving player",e);
            }
        }
    }

    public boolean saveWorld(MinecraftServer server){
        if (WORLD_DATA == null) {
            return false;
        }
        if(WORLD_DATA.isUpdate()){
            Path worldFile = worldDirectory.toPath().resolve(server.getWorldData().getLevelName()+".snbt");
            Path tempFile = null;
            try{
                tempFile = Files.createTempFile(worldDirectory.toPath(), worldFile.getFileName().toString(), ".tmp");
                Files.writeString(tempFile, SyrupSnbt.format(WORLD_DATA.writeNbt()));
                try {
                    Files.move(tempFile, worldFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(tempFile, worldFile, StandardCopyOption.REPLACE_EXISTING);
                }
                LOGGER.info("Saved world file to {}", worldFile);
                WORLD_DATA.clearUpdate();
                return true;
            } catch (Exception e){
                WORLD_DATA.triggerUpdate();
                LOGGER.error("Error saving world", e);
                return false;
            } finally {
                if (tempFile != null) {
                    try { Files.deleteIfExists(tempFile); } catch (Exception ignored) { }
                }
            }
        }
        return true;
    }

    public void savePlayers(MinecraftServer server){
        LOGGER.info("Saving all player data..");
        server.getPlayerList().getPlayers().stream().map(ServerPlayer::getUUID).forEach(
                UUID -> {
                    if(PLAYERS.containsKey(UUID)){
                        savePlayer(PLAYERS.get(UUID));
                    }
                }
        );
        LOGGER.info("All player data saved.");
    }

    public static Optional<PlayerData> getOrCreatePlayer(MinecraftServer server, UUID playerId) {
        if (PLAYERS.containsKey(playerId)) {
            return Optional.of(PLAYERS.get(playerId));
        }

        ServerPlayer player = server.getPlayerList().getPlayer(playerId);
        return Optional.ofNullable(player)
                .map(found -> PLAYERS.computeIfAbsent(playerId,
                        k -> new PlayerData(playerId, found.getName().getString())));
    }

    public static Optional<PlayerData> getOrCreatePlayer(@Nullable Player player) {
        if (player == null) {
            return Optional.empty();
        }

        return Optional.of(PLAYERS.computeIfAbsent(player.getUUID(),
                k -> new PlayerData(player.getUUID(), player.getName().getString())));
    }

    public static Optional<PlayerData> getSavedPlayerData(MinecraftServer server, UUID playerId) {
        PlayerData inMemory = PLAYERS.get(playerId);
        if (inMemory != null) {
            return Optional.of(inMemory);
        }
        Path path = server.getWorldPath(LevelResource.ROOT)
                .resolve(MOD_PATH).resolve(PLAYER_PATH).resolve(playerId + ".snbt");
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            net.minecraft.nbt.CompoundTag tag;
            tag = SyrupSnbt.parseCompound(Files.readString(path));
            return PlayerData.CODEC.parse(NbtOps.INSTANCE, tag.get("playerData")).result();
        } catch (Exception e) {
            LOGGER.warn("Could not read saved player data for {}", playerId, e);
            return Optional.empty();
        }
    }

    /** Persists a player data instance immediately via the active data manager. */
    public static boolean savePlayerData(PlayerData playerData) {
        DataManager manager = INSTANCE;
        if (manager == null) {
            return false;
        }
        manager.savePlayer(playerData);
        return !playerData.isUpdate() && !playerData.checkForHomeUpdates();
    }

    public static Optional<WorldData> getOrCreateWorld(MinecraftServer server){
        return Optional.of(Objects.requireNonNullElseGet(WORLD_DATA, () -> new WorldData(server.getWorldData().getLevelName())));
    }

    public static boolean setPendingTeleport(MinecraftServer server, UUID playerId, TeleportTarget target) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<TeleportTarget> previous = worldData.getPendingTeleport(playerId);
        worldData.setPendingTeleport(playerId, target);
        if (INSTANCE != null && INSTANCE.saveWorld(server)) return true;
        if (previous.isPresent()) {
            worldData.setPendingTeleport(playerId, previous.get());
        } else {
            worldData.clearPendingTeleport(playerId);
        }
        return false;
    }

    public static Optional<TeleportTarget> getPendingTeleport(UUID playerId) {
        return Optional.ofNullable(WORLD_DATA).flatMap(worldData -> worldData.getPendingTeleport(playerId));
    }

    public static void clearPendingTeleport(MinecraftServer server, UUID playerId) {
        if (WORLD_DATA != null) {
            Optional<TeleportTarget> pending = WORLD_DATA.getPendingTeleport(playerId);
            WORLD_DATA.clearPendingTeleport(playerId);
            if ((INSTANCE == null || !INSTANCE.saveWorld(server)) && pending.isPresent()) {
                WORLD_DATA.setPendingTeleport(playerId, pending.get());
            }
        }
    }

    /** Saves a mute entry atomically to world data and updates cached player data if loaded. */
    public static boolean setMute(MinecraftServer server, UUID playerId, MuteEntry entry) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<MuteEntry> previous = worldData.getMute(playerId);
        worldData.setMute(playerId, entry);
        if (INSTANCE != null && INSTANCE.saveWorld(server)) {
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
    public static boolean clearMute(MinecraftServer server, UUID playerId) {
        WorldData worldData = WORLD_DATA;
        if (worldData == null) {
            return false;
        }
        Optional<MuteEntry> previous = worldData.getMute(playerId);
        if (previous.isEmpty()) {
            return false;
        }
        worldData.clearMute(playerId);
        if (INSTANCE != null && INSTANCE.saveWorld(server)) {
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

    public void onServerTick(){
        currentTick++;
        if(currentTick % SyrupEssentialsConfig.get().persistence().autosaveIntervalTicks() == 0){
            savePlayers(minecraftServer);
            saveWorld(minecraftServer);
        }
    }

    public void flush() {
        WORLD_DATA = null;
        INSTANCE = null;
        PLAYERS.clear();
        currentTick = 0;
    }
}
