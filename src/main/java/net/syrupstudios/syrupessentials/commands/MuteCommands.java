package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.MuteEntry;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.MuteManager;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.command.SyrupSuggestions;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.server.SyrupProfile;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.NamedTextColor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Moderation commands for muting, unmuting, and listing muted players. */
public final class MuteCommands {
    private static final List<String> DURATION_SUGGESTIONS = List.of(
            "5m", "10m", "30m", "1h", "1d", "7d", "permanent"
    );

    private MuteCommands() {
    }

    private record TargetPlayer(UUID id, String name) {
    }

    /** Registers {@code /mute}, {@code /unmute}, and {@code /mutelist}. */
    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("mute", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(MuteCommands::suggestOnlinePlayers)
                        .executes(context -> mute(context, StringArgumentType.getString(context, "player"), ""))
                        .then(SyrupCommandBuilders.argument("duration_or_reason", StringArgumentType.greedyString())
                                .suggests(MuteCommands::suggestDurationOrReason)
                                .executes(context -> mute(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "duration_or_reason"))))));

        registrar.command("unmute", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(MuteCommands::suggestUnmuteTargets)
                        .executes(context -> unmute(context, StringArgumentType.getString(context, "player")))));

        registrar.command("mutelist", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.executes(MuteCommands::mutelist));
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = context.getSource().server().onlinePlayers().stream()
                .map(SyrupPlayer::name)
                .toList();
        return SyrupSuggestions.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestUnmuteTargets(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        SyrupServer server = context.getSource().server();
        Set<String> names = new LinkedHashSet<>();
        for (MuteEntry entry : MuteManager.getActiveMutes(server).values()) {
            names.add(entry.playerName());
        }
        for (SyrupPlayer player : server.onlinePlayers()) {
            names.add(player.name());
        }
        return SyrupSuggestions.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestDurationOrReason(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        if (builder.getRemaining().contains(" ")) {
            return builder.buildFuture();
        }
        return SyrupSuggestions.suggest(DURATION_SUGGESTIONS, builder);
    }

    private static int mute(CommandContext<SyrupCommandSource> context, String playerInput, String durationOrReason) {
        SyrupServer server = context.getSource().server();
        Optional<TargetPlayer> resolved = resolveTarget(server, playerInput, false);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        TargetPlayer target = resolved.get();

        String trimmedArgs = durationOrReason == null ? "" : durationOrReason.trim();
        long durationMs = MuteEntry.PERMANENT;
        String reason = "";
        if (!trimmedArgs.isEmpty()) {
            int splitIndex = findFirstWhitespace(trimmedArgs);
            String firstToken = splitIndex >= 0 ? trimmedArgs.substring(0, splitIndex) : trimmedArgs;
            String remainder = splitIndex >= 0 ? trimmedArgs.substring(splitIndex).trim() : "";
            MuteManager.DurationParseResult parsed = MuteManager.parseDurationToken(firstToken);
            if (parsed.isDurationToken()) {
                if (!parsed.valid()) {
                    context.getSource().sendFailure(Component.text(parsed.error()));
                    return 0;
                }
                durationMs = parsed.durationMs();
                reason = remainder;
            } else {
                reason = trimmedArgs;
            }
        }

        long now = System.currentTimeMillis();
        long expiresAt = durationMs > 0L ? now + durationMs : MuteEntry.PERMANENT;
        String actor = context.getSource().name();
        MuteEntry entry = new MuteEntry(target.name(), now, expiresAt, reason, actor);

        if (!DataManager.setMute(server, target.id(), entry)) {
            context.getSource().sendFailure(Component.text("Could not save mute entry."));
            return 0;
        }

        long effectiveDuration = durationMs;
        server.player(target.id()).ifPresent(onlineTarget -> onlineTarget.sendMessage(
                Component.text(MuteManager.formatAppliedToTargetMessage(entry, effectiveDuration), NamedTextColor.RED)));

        String summary = formatActorSummary(target.name(), durationMs, reason);
        context.getSource().sendSuccess(Component.text(summary), true);
        return 1;
    }

    private static int unmute(CommandContext<SyrupCommandSource> context, String playerInput) {
        SyrupServer server = context.getSource().server();
        Optional<TargetPlayer> resolved = resolveTarget(server, playerInput, true);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.text(playerInput + " is not muted."));
            return 0;
        }
        TargetPlayer target = resolved.get();
        if (MuteManager.getActiveMute(server, target.id()).isEmpty()
                || !DataManager.clearMute(server, target.id())) {
            context.getSource().sendFailure(Component.text(target.name() + " is not muted."));
            return 0;
        }

        server.player(target.id()).ifPresent(onlineTarget ->
                onlineTarget.sendMessage(Component.text("You have been unmuted.", NamedTextColor.GREEN)));

        context.getSource().sendSuccess(Component.text("Unmuted " + target.name() + "."), true);
        return 1;
    }

    private static int mutelist(CommandContext<SyrupCommandSource> context) {
        Map<UUID, MuteEntry> active = MuteManager.getActiveMutes(context.getSource().server());
        if (active.isEmpty()) {
            context.getSource().sendSuccess(Component.text("No players are currently muted."), false);
            return 1;
        }
        long now = System.currentTimeMillis();
        context.getSource().sendSuccess(Component.text("Muted players (" + active.size() + "):"), false);
        for (MuteEntry entry : active.values()) {
            String timeText = entry.isPermanent()
                    ? "permanent"
                    : MuteManager.formatDuration(entry.remainingMillis(now)) + " remaining";
            StringBuilder line = new StringBuilder("- ")
                    .append(entry.playerName())
                    .append(" (")
                    .append(timeText)
                    .append(')');
            if (entry.mutedBy() != null && !entry.mutedBy().isBlank()) {
                line.append(" by ").append(entry.mutedBy());
            }
            if (entry.reason() != null && !entry.reason().isBlank()) {
                line.append(": ").append(entry.reason());
            }
            context.getSource().sendSuccess(Component.text(line.toString()), false);
        }
        return 1;
    }

    private static Optional<TargetPlayer> resolveTarget(
            SyrupServer server,
            String input,
            boolean requireExistingMute
    ) {
        for (SyrupPlayer online : server.onlinePlayers()) {
            String name = online.name();
            if (name.equalsIgnoreCase(input)) {
                return Optional.of(new TargetPlayer(online.uuid(), name));
            }
        }

        for (Map.Entry<UUID, MuteEntry> entry : DataManager.getAllMutes().entrySet()) {
            if (entry.getValue().playerName().equalsIgnoreCase(input)) {
                return Optional.of(new TargetPlayer(entry.getKey(), entry.getValue().playerName()));
            }
        }

        try {
            UUID parsedId = UUID.fromString(input);
            Optional<SyrupPlayer> online = server.player(parsedId);
            if (online.isPresent()) {
                return Optional.of(new TargetPlayer(parsedId, online.get().name()));
            }
            Optional<MuteEntry> existingMute = DataManager.getMute(parsedId);
            if (existingMute.isPresent()) {
                return Optional.of(new TargetPlayer(parsedId, existingMute.get().playerName()));
            }
            if (!requireExistingMute) {
                Optional<PlayerData> savedData = DataManager.getSavedPlayerData(server, parsedId);
                if (savedData.isPresent()) {
                    return Optional.of(new TargetPlayer(parsedId, savedData.get().getPlayerName()));
                }
                if (server.hasPlayerData(parsedId)) {
                    return Optional.of(new TargetPlayer(parsedId, parsedId.toString()));
                }
            }
            return Optional.empty();
        } catch (IllegalArgumentException ignored) {
        }

        Optional<SyrupProfile> cached = server.cachedProfile(input);
        if (cached.isPresent()) {
            SyrupProfile found = cached.get();
            if (DataManager.getMute(found.uuid()).isPresent()
                    || (!requireExistingMute && server.hasPlayerData(found.uuid()))) {
                return Optional.of(new TargetPlayer(found.uuid(), found.name()));
            }
        }
        return Optional.empty();
    }

    private static int findFirstWhitespace(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isWhitespace(text.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String formatActorSummary(String targetName, long durationMs, String reason) {
        StringBuilder sb = new StringBuilder("Muted ").append(targetName);
        if (durationMs > 0L) {
            sb.append(" for ").append(MuteManager.formatDuration(durationMs)).append('.');
        } else {
            sb.append(" permanently.");
        }
        if (reason != null && !reason.isBlank()) {
            sb.append(" Reason: ").append(reason.trim());
        }
        return sb.toString();
    }
}
