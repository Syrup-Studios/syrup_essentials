package net.syrupstudios.syrupessentials.util;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.MuteEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Evaluates active mutes, parses mute durations, and blocks chat or configured commands for muted players. */
public final class MuteManager {
    public static final long MAX_DURATION_MS = 3650L * 24L * 60L * 60L * 1000L;

    private static final Pattern DURATION_PATTERN = Pattern.compile("^(\\d+[smhdwSMHDW])+$");
    private static final Pattern DURATION_PART_PATTERN = Pattern.compile("(\\d+)([smhdwSMHDW])");

    private MuteManager() {
    }

    /** Result of parsing an optional mute duration token. */
    public record DurationParseResult(boolean isDurationToken, boolean valid, long durationMs, String error) {
    }

    /** Returns the active mute for {@code playerId}, clearing and reporting expiry when elapsed. */
    public static Optional<MuteEntry> getActiveMute(MinecraftServer server, UUID playerId) {
        Optional<MuteEntry> stored = DataManager.getMute(playerId);
        if (stored.isEmpty()) {
            return Optional.empty();
        }
        MuteEntry entry = stored.get();
        long now = System.currentTimeMillis();
        if (entry.isExpired(now)) {
            DataManager.clearMute(server, playerId);
            if (server != null) {
                ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                if (online != null) {
                    online.sendSystemMessage(Component.literal("Your mute has expired.").withStyle(ChatFormatting.GREEN));
                }
            }
            return Optional.empty();
        }
        return stored;
    }

    /** Returns true if {@code player} is muted under active config, sending a red mute notice. */
    public static boolean checkAndNotifyMuted(MinecraftServer server, ServerPlayer player) {
        if (player == null || !SyrupEssentialsConfig.get().admin().mute().enabled()) {
            return false;
        }
        Optional<MuteEntry> active = getActiveMute(server, player.getUUID());
        if (active.isEmpty()) {
            return false;
        }
        String text = formatMutedMessage(active.get(), System.currentTimeMillis());
        player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
        return true;
    }

    /** Returns true when a command string matches configured blocked commands for a muted player. */
    public static boolean shouldBlockCommand(MinecraftServer server, ServerPlayer player, String rawCommand) {
        if (player == null || rawCommand == null || !SyrupEssentialsConfig.get().admin().mute().enabled()) {
            return false;
        }
        String stripped = rawCommand.trim();
        if (stripped.startsWith("/")) {
            stripped = stripped.substring(1).trim();
        }
        if (stripped.isEmpty()) {
            return false;
        }
        int spaceIndex = stripped.indexOf(' ');
        String root = (spaceIndex >= 0 ? stripped.substring(0, spaceIndex) : stripped).toLowerCase(Locale.ROOT);
        int colonIndex = root.indexOf(':');
        String unqualified = colonIndex >= 0 && colonIndex + 1 < root.length()
                ? root.substring(colonIndex + 1)
                : root;

        for (String configured : SyrupEssentialsConfig.get().admin().mute().blockedCommands()) {
            if (configured == null) {
                continue;
            }
            String normalized = configured.trim().toLowerCase(Locale.ROOT);
            if (normalized.startsWith("/")) {
                normalized = normalized.substring(1).trim();
            }
            if (!normalized.isEmpty() && (normalized.equals(root) || normalized.equals(unqualified))) {
                return checkAndNotifyMuted(server, player);
            }
        }
        return false;
    }

    /** Synchronizes cached mute state and reminds muted players upon joining the server. */
    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null) {
            return;
        }
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        Optional<MuteEntry> active = getActiveMute(server, player.getUUID());
        DataManager.getOrCreatePlayer(player).ifPresent(data -> data.updateMuted(active.isPresent()));
        if (active.isPresent() && SyrupEssentialsConfig.get().admin().mute().enabled()) {
            String text = formatMutedMessage(active.get(), System.currentTimeMillis());
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.RED));
        }
    }

    /** Returns all currently active mutes sorted case-insensitively by player name. */
    public static Map<UUID, MuteEntry> getActiveMutes(MinecraftServer server) {
        List<Map.Entry<UUID, MuteEntry>> active = new ArrayList<>();
        for (Map.Entry<UUID, MuteEntry> candidate : DataManager.getAllMutes().entrySet()) {
            getActiveMute(server, candidate.getKey()).ifPresent(entry -> active.add(Map.entry(candidate.getKey(), entry)));
        }
        active.sort(Comparator
                .comparing((Map.Entry<UUID, MuteEntry> e) -> e.getValue().playerName(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.getKey().toString()));
        Map<UUID, MuteEntry> sorted = new LinkedHashMap<>();
        for (Map.Entry<UUID, MuteEntry> entry : active) {
            sorted.put(entry.getKey(), entry.getValue());
        }
        return sorted;
    }

    /** Parses a duration token such as {@code 30s}, {@code 1h30m}, or {@code permanent}. */
    public static DurationParseResult parseDurationToken(String token) {
        if (token == null || token.isBlank()) {
            return new DurationParseResult(false, false, MuteEntry.PERMANENT, "");
        }
        String trimmed = token.trim();
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.equals("permanent") || lower.equals("perm") || lower.equals("forever") || lower.equals("infinite")) {
            return new DurationParseResult(true, true, MuteEntry.PERMANENT, "");
        }
        if (!DURATION_PATTERN.matcher(trimmed).matches()) {
            return new DurationParseResult(false, false, MuteEntry.PERMANENT, "");
        }

        long totalMs = 0L;
        Matcher matcher = DURATION_PART_PATTERN.matcher(trimmed);
        while (matcher.find()) {
            long amount;
            try {
                amount = Long.parseLong(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return new DurationParseResult(true, false, MuteEntry.PERMANENT,
                        "Duration exceeds the maximum allowed mute length.");
            }
            long unitMs = switch (Character.toLowerCase(matcher.group(2).charAt(0))) {
                case 's' -> 1000L;
                case 'm' -> 60_000L;
                case 'h' -> 3_600_000L;
                case 'd' -> 86_400_000L;
                case 'w' -> 604_800_000L;
                default -> 0L;
            };
            try {
                long partMs = Math.multiplyExact(amount, unitMs);
                totalMs = Math.addExact(totalMs, partMs);
            } catch (ArithmeticException ignored) {
                return new DurationParseResult(true, false, MuteEntry.PERMANENT,
                        "Duration exceeds the maximum allowed mute length.");
            }
        }
        if (totalMs <= 0L) {
            return new DurationParseResult(true, false, MuteEntry.PERMANENT, "Duration must be greater than 0.");
        }
        if (totalMs > MAX_DURATION_MS) {
            return new DurationParseResult(true, false, MuteEntry.PERMANENT,
                    "Duration exceeds the maximum allowed mute length.");
        }
        return new DurationParseResult(true, true, totalMs, "");
    }

    /** Formats a positive millisecond duration into compact {@code d h m s} units. */
    public static String formatDuration(long millis) {
        long totalSeconds = Math.max(1L, (millis + 999L) / 1000L);
        long days = totalSeconds / 86_400L;
        long hours = (totalSeconds % 86_400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder sb = new StringBuilder();
        appendUnit(sb, days, 'd');
        appendUnit(sb, hours, 'h');
        appendUnit(sb, minutes, 'm');
        appendUnit(sb, seconds, 's');
        return sb.toString();
    }

    private static void appendUnit(StringBuilder sb, long value, char unit) {
        if (value > 0L) {
            if (!sb.isEmpty()) {
                sb.append(' ');
            }
            sb.append(value).append(unit);
        }
    }

    /** Formats the block/reminder notice shown to a muted player. */
    public static String formatMutedMessage(MuteEntry entry, long nowMs) {
        long remainingMs = entry.isPermanent() ? MuteEntry.PERMANENT : entry.remainingMillis(nowMs);
        return formatMuteNotice("You are muted", remainingMs, entry.reason());
    }

    /** Formats the notification sent to the target when a mute is applied. */
    public static String formatAppliedToTargetMessage(MuteEntry entry, long durationMs) {
        long effectiveDuration = entry.isPermanent() ? MuteEntry.PERMANENT : durationMs;
        return formatMuteNotice("You have been muted", effectiveDuration, entry.reason());
    }

    private static String formatMuteNotice(String prefix, long durationMs, String reason) {
        StringBuilder sb = new StringBuilder(prefix);
        if (durationMs > 0L) {
            sb.append(" for ").append(formatDuration(durationMs));
        }
        sb.append('.');
        if (reason != null && !reason.isBlank()) {
            sb.append(" Reason: ").append(reason.trim());
        }
        return sb.toString();
    }
}
