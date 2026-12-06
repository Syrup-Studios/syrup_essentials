package net.syrupstudios.syrupessentials.util;

import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.KitDefinition;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.nbt.SyrupNumber;
import net.syrupstudios.syruplibrary.api.nbt.SyrupSnbt;
import net.syrupstudios.syruplibrary.api.nbt.SyrupTag;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.NamedTextColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Loads, persists, and distributes server item kits with per-player claim tracking. */
public final class KitManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");
    private static final String MOD_PATH = "syrup_essential_data";
    private static final String WORLD_PATH = "world_data";
    private static final String KITS_FILE = "kits.snbt";

    private static final Map<String, KitDefinition> KITS = new HashMap<>();
    private static final Map<String, Map<String, Long>> CLAIMS = new HashMap<>();

    private KitManager() {
    }

    /** Result of a player attempting to claim a kit. */
    public record ClaimResult(boolean granted, String message) {
    }

    /** Loads kit definitions and claim history for {@code server}. */
    public static void load(SyrupServer server) {
        KITS.clear();
        CLAIMS.clear();
        Path file = kitsFile(server);
        if (!Files.exists(file)) {
            return;
        }
        try {
            SyrupCompound root = SyrupSnbt.parse(Files.readString(file));
            Optional<SyrupCompound> payloadOpt = root.getCompound("kitsData");
            if (payloadOpt.isEmpty()) {
                return;
            }
            SyrupCompound payload = payloadOpt.get();
            payload.getCompound("kits").ifPresent(kitsTag -> {
                for (String key : kitsTag.keys()) {
                    kitsTag.getCompound(key).ifPresentOrElse(
                            entry -> {
                                try {
                                    KITS.put(normalizeKey(key), KitDefinition.read(entry));
                                } catch (Exception e) {
                                    LOGGER.error("Error reading kit '{}' from {}", key, file, e);
                                }
                            },
                            () -> LOGGER.error("Invalid kit entry '{}' in {}", key, file)
                    );
                }
            });
            payload.getCompound("claims").ifPresent(claimsTag -> {
                for (String playerId : claimsTag.keys()) {
                    claimsTag.getCompound(playerId).ifPresent(playerClaims -> {
                        Map<String, Long> copy = new HashMap<>();
                        for (String kitKey : playerClaims.keys()) {
                            Optional<SyrupTag> tsTag = playerClaims.get(kitKey);
                            if (tsTag.isPresent() && tsTag.get() instanceof SyrupNumber number) {
                                copy.put(normalizeKey(kitKey), number.longValue());
                            }
                        }
                        CLAIMS.put(playerId, copy);
                    });
                }
            });
        } catch (Exception e) {
            LOGGER.error("Error loading kits from {}", file, e);
        }
    }

    /** Clears in-memory kit state when the server stops. */
    public static void flush() {
        KITS.clear();
        CLAIMS.clear();
    }

    /** Returns all kits sorted case-insensitively by name. */
    public static List<KitDefinition> listKits() {
        List<KitDefinition> list = new ArrayList<>(KITS.values());
        list.sort(Comparator.comparing(KitDefinition::name, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    /** Returns the kit matching {@code name} case-insensitively. */
    public static Optional<KitDefinition> getKit(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(KITS.get(normalizeKey(name)));
    }

    /** Creates or replaces a kit and persists immediately. */
    public static boolean putKit(SyrupServer server, KitDefinition definition) {
        String key = normalizeKey(definition.name());
        KitDefinition previous = KITS.put(key, definition);
        if (save(server)) {
            return true;
        }
        if (previous != null) {
            KITS.put(key, previous);
        } else {
            KITS.remove(key);
        }
        return false;
    }

    /** Deletes a kit and clears all stored claim timestamps for it. */
    public static boolean deleteKit(SyrupServer server, String name) {
        String key = normalizeKey(name);
        KitDefinition previous = KITS.remove(key);
        if (previous == null) {
            return false;
        }
        Map<String, Long> removedClaims = new HashMap<>();
        for (Map.Entry<String, Map<String, Long>> entry : CLAIMS.entrySet()) {
            Long ts = entry.getValue().remove(key);
            if (ts != null) {
                removedClaims.put(entry.getKey(), ts);
            }
        }
        if (save(server)) {
            return true;
        }
        KITS.put(key, previous);
        removedClaims.forEach((playerId, ts) -> CLAIMS.computeIfAbsent(playerId, k -> new HashMap<>()).put(key, ts));
        return false;
    }

    /** Updates the auto-grant flag on an existing kit. */
    public static boolean setAutoGrant(SyrupServer server, String name, boolean autoGrant) {
        Optional<KitDefinition> existing = getKit(name);
        if (existing.isEmpty()) {
            return false;
        }
        KitDefinition current = existing.get();
        return putKit(server, new KitDefinition(current.name(), current.cooldownSeconds(), autoGrant, current.items()));
    }

    /** Updates the cooldown on an existing kit without modifying its items or claim history. */
    public static boolean setCooldown(SyrupServer server, String name, long cooldownSeconds) {
        Optional<KitDefinition> existing = getKit(name);
        if (existing.isEmpty()) {
            return false;
        }
        KitDefinition current = existing.get();
        return putKit(server, new KitDefinition(current.name(), cooldownSeconds, current.autoGrant(), current.items()));
    }

    /** Resets claim history for one kit across all players, returning the number of cleared records. */
    public static int resetKitForAll(SyrupServer server, String name) {
        String key = normalizeKey(name);
        Map<String, Long> removed = new HashMap<>();
        for (Map.Entry<String, Map<String, Long>> entry : CLAIMS.entrySet()) {
            Long ts = entry.getValue().remove(key);
            if (ts != null) {
                removed.put(entry.getKey(), ts);
            }
        }
        if (removed.isEmpty()) {
            return 0;
        }
        if (save(server)) {
            return removed.size();
        }
        removed.forEach((playerId, ts) -> CLAIMS.computeIfAbsent(playerId, k -> new HashMap<>()).put(key, ts));
        return -1;
    }

    /** Resets claim history for one kit for a single player. */
    public static boolean resetKitForPlayer(SyrupServer server, String name, UUID playerId) {
        String key = normalizeKey(name);
        Map<String, Long> playerClaims = CLAIMS.get(playerId.toString());
        if (playerClaims == null) {
            return false;
        }
        Long previous = playerClaims.remove(key);
        if (previous == null) {
            return false;
        }
        if (save(server)) {
            return true;
        }
        playerClaims.put(key, previous);
        return false;
    }

    /** Grants kit items directly to {@code player} without checking cooldowns. */
    public static void giveItems(SyrupPlayer player, KitDefinition kit) {
        boolean dropExcess = SyrupEssentialsConfig.get().kits().dropExcessItems();
        player.giveItems(kit.copyItems(), dropExcess);
    }

    /** Attempts to claim a kit for {@code player}, enforcing one-time and cooldown rules. */
    public static ClaimResult claimKit(SyrupServer server, SyrupPlayer player, String name) {
        Optional<KitDefinition> kitOpt = getKit(name);
        if (kitOpt.isEmpty()) {
            return new ClaimResult(false, "Kit '" + name + "' was not found.");
        }
        KitDefinition kit = kitOpt.get();
        String key = normalizeKey(kit.name());
        String playerId = player.uuid().toString();
        Map<String, Long> playerClaims = CLAIMS.get(playerId);
        Long lastClaim = playerClaims == null ? null : playerClaims.get(key);
        long now = System.currentTimeMillis();

        if (lastClaim != null) {
            if (kit.isOneTime()) {
                return new ClaimResult(false, "You have already claimed kit '" + kit.name() + "'.");
            }
            if (kit.cooldownSeconds() > 0L) {
                long cooldownMs = kit.cooldownSeconds() * 1000L;
                long elapsed = now - lastClaim;
                if (elapsed < cooldownMs) {
                    String remaining = MuteManager.formatDuration(cooldownMs - elapsed);
                    return new ClaimResult(false,
                            "You must wait " + remaining + " before claiming kit '" + kit.name() + "' again.");
                }
            }
        }

        giveItems(player, kit);
        if (kit.isOneTime() || kit.cooldownSeconds() > 0L) {
            CLAIMS.computeIfAbsent(playerId, k -> new HashMap<>()).put(key, now);
            save(server);
        }
        return new ClaimResult(true, "Claimed kit '" + kit.name() + "'.");
    }

    /** Grants any auto-grant kits that {@code player} has not yet claimed on join. */
    public static void grantAutoKitsOnJoin(SyrupPlayer player) {
        if (player == null || !SyrupEssentialsConfig.get().kits().enabled()) {
            return;
        }
        SyrupServer server = player.server();
        String playerId = player.uuid().toString();
        Map<String, Long> playerClaims = CLAIMS.get(playerId);
        long now = System.currentTimeMillis();
        boolean changed = false;

        for (KitDefinition kit : listKits()) {
            if (!kit.autoGrant()) {
                continue;
            }
            String key = normalizeKey(kit.name());
            if (playerClaims != null && playerClaims.containsKey(key)) {
                continue;
            }
            giveItems(player, kit);
            CLAIMS.computeIfAbsent(playerId, k -> new HashMap<>()).put(key, now);
            playerClaims = CLAIMS.get(playerId);
            changed = true;
            player.sendMessage(Component.text("Received starter kit '" + kit.name() + "'.", NamedTextColor.GREEN));
        }
        if (changed) {
            save(server);
        }
    }

    /** Formats a kit cooldown value for human-readable display. */
    public static String formatCooldown(long cooldownSeconds) {
        if (cooldownSeconds < 0L) {
            return "one-time";
        }
        if (cooldownSeconds == 0L) {
            return "no cooldown";
        }
        return MuteManager.formatDuration(cooldownSeconds * 1000L) + " cooldown";
    }

    private static Path kitsFile(SyrupServer server) {
        return server.worldDirectory()
                .resolve(MOD_PATH)
                .resolve(WORLD_PATH)
                .resolve(KITS_FILE);
    }

    private static boolean save(SyrupServer server) {
        Path file = kitsFile(server);
        Path parent = file.getParent();
        Path tempFile = null;
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            SyrupCompound kitsTag = new SyrupCompound();
            for (Map.Entry<String, KitDefinition> entry : KITS.entrySet()) {
                kitsTag.putCompound(entry.getKey(), entry.getValue().write());
            }
            SyrupCompound claimsTag = new SyrupCompound();
            Map<String, Map<String, Long>> cleanClaims = new LinkedHashMap<>();
            CLAIMS.forEach((playerId, map) -> {
                if (!map.isEmpty()) {
                    cleanClaims.put(playerId, Map.copyOf(map));
                }
            });
            for (Map.Entry<String, Map<String, Long>> entry : cleanClaims.entrySet()) {
                SyrupCompound playerTag = new SyrupCompound();
                entry.getValue().forEach(playerTag::putLong);
                claimsTag.putCompound(entry.getKey(), playerTag);
            }
            SyrupCompound payload = new SyrupCompound();
            payload.putCompound("kits", kitsTag);
            payload.putCompound("claims", claimsTag);

            SyrupCompound root = new SyrupCompound();
            root.putCompound("kitsData", payload);

            tempFile = Files.createTempFile(parent, KITS_FILE, ".tmp");
            Files.writeString(tempFile, SyrupSnbt.write(root, true));
            try {
                Files.move(tempFile, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (Exception e) {
            LOGGER.error("Error saving kits to {}", file, e);
            return false;
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static String normalizeKey(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
