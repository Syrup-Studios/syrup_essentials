package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.MuteEntry;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.MuteManager;
import net.syrupstudios.syruplibrary.command.SyrupCommands;

import java.nio.file.Files;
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
    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("mute", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(MuteCommands::suggestOnlinePlayers)
                        .executes(context -> mute(context, StringArgumentType.getString(context, "player"), ""))
                        .then(Commands.argument("duration_or_reason", StringArgumentType.greedyString())
                                .suggests(MuteCommands::suggestDurationOrReason)
                                .executes(context -> mute(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "duration_or_reason"))))));

        registrar.command("unmute", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(MuteCommands::suggestUnmuteTargets)
                        .executes(context -> unmute(context, StringArgumentType.getString(context, "player")))));

        registrar.command("mutelist", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().mute().enabled(),
                command -> command.executes(MuteCommands::mutelist));
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayers(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = context.getSource().getServer().getPlayerList().getPlayers().stream()
                .map(player -> player.getName().getString())
                .toList();
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestUnmuteTargets(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        MinecraftServer server = context.getSource().getServer();
        Set<String> names = new LinkedHashSet<>();
        for (MuteEntry entry : MuteManager.getActiveMutes(server).values()) {
            names.add(entry.playerName());
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            names.add(player.getName().getString());
        }
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestDurationOrReason(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        if (builder.getRemaining().contains(" ")) {
            return builder.buildFuture();
        }
        return SharedSuggestionProvider.suggest(DURATION_SUGGESTIONS, builder);
    }

    private static int mute(CommandContext<CommandSourceStack> context, String playerInput, String durationOrReason) {
        MinecraftServer server = context.getSource().getServer();
        Optional<TargetPlayer> resolved = resolveTarget(server, playerInput, false);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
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
                    context.getSource().sendFailure(Component.literal(parsed.error()));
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
        String actor = context.getSource().getTextName();
        MuteEntry entry = new MuteEntry(target.name(), now, expiresAt, reason, actor);

        if (!DataManager.setMute(server, target.id(), entry)) {
            context.getSource().sendFailure(Component.literal("Could not save mute entry."));
            return 0;
        }

        ServerPlayer onlineTarget = server.getPlayerList().getPlayer(target.id());
        if (onlineTarget != null) {
            onlineTarget.sendSystemMessage(Component.literal(
                    MuteManager.formatAppliedToTargetMessage(entry, durationMs)).withStyle(ChatFormatting.RED));
        }

        String summary = formatActorSummary(target.name(), durationMs, reason);
        context.getSource().sendSuccess(() -> Component.literal(summary), true);
        return 1;
    }

    private static int unmute(CommandContext<CommandSourceStack> context, String playerInput) {
        MinecraftServer server = context.getSource().getServer();
        Optional<TargetPlayer> resolved = resolveTarget(server, playerInput, true);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal(playerInput + " is not muted."));
            return 0;
        }
        TargetPlayer target = resolved.get();
        if (MuteManager.getActiveMute(server, target.id()).isEmpty()
                || !DataManager.clearMute(server, target.id())) {
            context.getSource().sendFailure(Component.literal(target.name() + " is not muted."));
            return 0;
        }

        ServerPlayer onlineTarget = server.getPlayerList().getPlayer(target.id());
        if (onlineTarget != null) {
            onlineTarget.sendSystemMessage(Component.literal("You have been unmuted.").withStyle(ChatFormatting.GREEN));
        }

        context.getSource().sendSuccess(() -> Component.literal("Unmuted " + target.name() + "."), true);
        return 1;
    }

    private static int mutelist(CommandContext<CommandSourceStack> context) {
        Map<UUID, MuteEntry> active = MuteManager.getActiveMutes(context.getSource().getServer());
        if (active.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal("No players are currently muted."), false);
            return 1;
        }
        long now = System.currentTimeMillis();
        context.getSource().sendSuccess(
                () -> Component.literal("Muted players (" + active.size() + "):"), false);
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
            String formatted = line.toString();
            context.getSource().sendSuccess(() -> Component.literal(formatted), false);
        }
        return 1;
    }

    private static Optional<TargetPlayer> resolveTarget(
            MinecraftServer server,
            String input,
            boolean requireExistingMute
    ) {
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            String name = online.getName().getString();
            if (name.equalsIgnoreCase(input)) {
                return Optional.of(new TargetPlayer(online.getUUID(), name));
            }
        }

        for (Map.Entry<UUID, MuteEntry> entry : DataManager.getAllMutes().entrySet()) {
            if (entry.getValue().playerName().equalsIgnoreCase(input)) {
                return Optional.of(new TargetPlayer(entry.getKey(), entry.getValue().playerName()));
            }
        }

        try {
            UUID parsedId = UUID.fromString(input);
            ServerPlayer online = server.getPlayerList().getPlayer(parsedId);
            if (online != null) {
                return Optional.of(new TargetPlayer(parsedId, online.getName().getString()));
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
                if (isKnownPlayer(server, parsedId)) {
                    return Optional.of(new TargetPlayer(parsedId, parsedId.toString()));
                }
            }
            return Optional.empty();
        } catch (IllegalArgumentException ignored) {
        }

        Optional<TargetPlayer> cached = findCachedProfile(server, input);
        if (cached.isPresent()) {
            TargetPlayer found = cached.get();
            if (DataManager.getMute(found.id()).isPresent()
                    || (!requireExistingMute && isKnownPlayer(server, found.id()))) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    private static Optional<TargetPlayer> findCachedProfile(MinecraftServer server, String input) {
        //? if >=1.21.11 {
        /*return server.services().nameToIdCache().get(input)
                .map(profile -> new TargetPlayer(profile.id(), profile.name()));
        *///?} else {
        var cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(input)
                .map(profile -> new TargetPlayer(profile.getId(), profile.getName()));
        //?}
    }

    private static boolean isKnownPlayer(MinecraftServer server, UUID playerId) {
        return Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(playerId + ".dat"));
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
