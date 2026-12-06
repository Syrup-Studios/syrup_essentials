package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.KitDefinition;
import net.syrupstudios.syrupessentials.util.KitManager;
import net.syrupstudios.syrupessentials.util.MuteManager;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.command.SyrupSuggestions;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Kit management and player kit claim commands ({@code /kit} and {@code /give_me_kit}). */
public final class KitCommands {
    private static final List<String> COOLDOWN_SUGGESTIONS = List.of(
            "once", "0", "5m", "1h", "1d", "7d"
    );

    private KitCommands() {
    }

    private record TargetPlayer(UUID id, String name) {
    }

    /** Registers {@code /kit} for game masters and {@code /give_me_kit} for all players. */
    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("kit", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().kits().enabled(),
                command -> command
                        .then(SyrupCommandBuilders.literal("list")
                                .executes(KitCommands::listKits))
                        .then(SyrupCommandBuilders.literal("show")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> showKit(context, StringArgumentType.getString(context, "name")))))
                        .then(SyrupCommandBuilders.literal("create_from_player_inv")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .executes(context -> createFromInventory(
                                                context, StringArgumentType.getString(context, "name"), "once", false))
                                        .then(SyrupCommandBuilders.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> createFromInventory(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"),
                                                        false)))))
                        .then(SyrupCommandBuilders.literal("create_from_player_hotbar")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .executes(context -> createFromInventory(
                                                context, StringArgumentType.getString(context, "name"), "once", true))
                                        .then(SyrupCommandBuilders.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> createFromInventory(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"),
                                                        true)))))
                        .then(SyrupCommandBuilders.literal("delete")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> deleteKit(context, StringArgumentType.getString(context, "name")))))
                        .then(SyrupCommandBuilders.literal("give")
                                .then(SyrupCommandBuilders.argument("players", SyrupArguments.players())
                                        .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                                .suggests(KitCommands::suggestKitNames)
                                                .executes(KitCommands::giveKit))))
                        .then(SyrupCommandBuilders.literal("reset")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> resetKitAll(context, StringArgumentType.getString(context, "name")))
                                        .then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                                                .suggests(KitCommands::suggestOnlinePlayers)
                                                .executes(context -> resetKitPlayer(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "player"))))))
                        .then(SyrupCommandBuilders.literal("reset_cooldown")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> resetKitAll(context, StringArgumentType.getString(context, "name")))
                                        .then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                                                .suggests(KitCommands::suggestOnlinePlayers)
                                                .executes(context -> resetKitPlayer(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "player"))))))
                        .then(SyrupCommandBuilders.literal("cooldown")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .then(SyrupCommandBuilders.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> setCooldown(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"))))))
                        .then(SyrupCommandBuilders.literal("autogrant")
                                .then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .then(SyrupCommandBuilders.argument("enabled", BoolArgumentType.bool())
                                                .executes(context -> setAutoGrant(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        BoolArgumentType.getBool(context, "enabled")))))));

        registrar.command("give_me_kit", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().kits().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("name", StringArgumentType.word())
                        .suggests(KitCommands::suggestClaimableKits)
                        .executes(context -> claimKit(context, StringArgumentType.getString(context, "name")))));
    }

    private static CompletableFuture<Suggestions> suggestKitNames(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = KitManager.listKits().stream().map(KitDefinition::name).toList();
        return SyrupSuggestions.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestClaimableKits(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        SyrupCommandSource source = context.getSource();
        List<String> names = KitManager.listKits().stream()
                .map(KitDefinition::name)
                .filter(name -> canClaimKit(source, name))
                .toList();
        return SyrupSuggestions.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestCooldowns(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        return SyrupSuggestions.suggest(COOLDOWN_SUGGESTIONS, builder);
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

    private static int listKits(CommandContext<SyrupCommandSource> context) {
        List<KitDefinition> kits = KitManager.listKits();
        if (kits.isEmpty()) {
            context.getSource().sendSuccess(Component.text("No kits have been created."), false);
            return 1;
        }
        context.getSource().sendSuccess(Component.text("Kits (" + kits.size() + "):"), false);
        for (KitDefinition kit : kits) {
            String autoTag = kit.autoGrant() ? " [auto]" : "";
            String line = "- " + kit.name() + " (" + kit.items().size() + " items, "
                    + KitManager.formatCooldown(kit.cooldownSeconds()) + ")" + autoTag;
            context.getSource().sendSuccess(Component.text(line), false);
        }
        return kits.size();
    }

    private static int showKit(CommandContext<SyrupCommandSource> context, String name) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        String header = "Kit '" + kit.name() + "' (" + KitManager.formatCooldown(kit.cooldownSeconds())
                + (kit.autoGrant() ? ", auto-grant" : "") + "):";
        context.getSource().sendSuccess(Component.text(header), false);
        SyrupServer server = context.getSource().server();
        for (SyrupCompound item : kit.items()) {
            int count = item.getInt("count")
                    .or(() -> item.getByte("Count").map(Byte::intValue))
                    .orElse(1);
            Component itemName = server.itemDisplayName(item)
                    .orElseGet(() -> Component.text(item.getString("id").orElse("unknown")));
            context.getSource().sendSuccess(Component.text("- " + count + "x ").append(itemName), false);
        }
        return 1;
    }

    private static int createFromInventory(
            CommandContext<SyrupCommandSource> context,
            String name,
            String cooldownArg,
            boolean hotbarOnly
    ) {
        Optional<SyrupPlayer> maybePlayer = context.getSource().player();
        if (maybePlayer.isEmpty()) {
            context.getSource().sendFailure(Component.text("Only a player can create a kit from inventory."));
            return 0;
        }
        Optional<Long> cooldownSeconds = parseCooldownSeconds(cooldownArg);
        if (cooldownSeconds.isEmpty()) {
            context.getSource().sendFailure(Component.text(
                    "Invalid cooldown '" + cooldownArg + "'. Use once, 0, seconds, or a duration like 1h or 7d."));
            return 0;
        }

        List<SyrupCompound> items = maybePlayer.get().captureInventoryItems(hotbarOnly);
        if (items.isEmpty()) {
            context.getSource().sendFailure(Component.text(
                    hotbarOnly ? "Your hotbar is empty." : "Your inventory is empty."));
            return 0;
        }

        boolean autoGrant = KitManager.getKit(name).map(KitDefinition::autoGrant).orElse(false);
        KitDefinition definition = new KitDefinition(name, cooldownSeconds.get(), autoGrant, items);
        if (!KitManager.putKit(context.getSource().server(), definition)) {
            context.getSource().sendFailure(Component.text("Could not save kit '" + name + "'."));
            return 0;
        }
        String summary = "Saved kit '" + name + "' with " + items.size() + " item stack(s) ("
                + KitManager.formatCooldown(cooldownSeconds.get()) + ").";
        context.getSource().sendSuccess(Component.text(summary), true);
        return 1;
    }

    private static int deleteKit(CommandContext<SyrupCommandSource> context, String name) {
        Optional<KitDefinition> existing = KitManager.getKit(name);
        if (existing.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        if (!KitManager.deleteKit(context.getSource().server(), existing.get().name())) {
            context.getSource().sendFailure(Component.text("Could not delete kit '" + existing.get().name() + "'."));
            return 0;
        }
        String deletedName = existing.get().name();
        context.getSource().sendSuccess(Component.text("Deleted kit '" + deletedName + "'."), true);
        return 1;
    }

    private static int giveKit(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        Collection<SyrupPlayer> targets = SyrupArguments.getPlayers(context, "players");
        String name = StringArgumentType.getString(context, "name");
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        SyrupServer server = context.getSource().server();
        if (targets.size() == 1) {
            SyrupPlayer target = targets.iterator().next();
            KitManager.ClaimResult result = KitManager.claimKit(server, target, kit.name());
            if (!result.granted()) {
                context.getSource().sendFailure(Component.text(
                        target.name() + " cannot receive kit '" + kit.name() + "': " + result.message()));
                return 0;
            }
            target.sendMessage(Component.text("You received kit '" + kit.name() + "'."));
            context.getSource().sendSuccess(Component.text(
                    "Gave kit '" + kit.name() + "' to " + target.name() + "."), true);
            return 1;
        }

        int granted = 0;
        int skipped = 0;
        for (SyrupPlayer target : targets) {
            KitManager.ClaimResult result = KitManager.claimKit(server, target, kit.name());
            if (result.granted()) {
                granted++;
                target.sendMessage(Component.text("You received kit '" + kit.name() + "'."));
            } else {
                skipped++;
            }
        }
        if (granted == 0) {
            context.getSource().sendFailure(Component.text(
                    "No players were eligible to receive kit '" + kit.name() + "'."));
            return 0;
        }
        String summary = skipped > 0
                ? "Gave kit '" + kit.name() + "' to " + granted + " player(s) ("
                        + skipped + " skipped due to cooldown or prior claim)."
                : "Gave kit '" + kit.name() + "' to " + granted + " player(s).";
        context.getSource().sendSuccess(Component.text(summary), true);
        return granted;
    }

    private static int resetKitAll(CommandContext<SyrupCommandSource> context, String name) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        int cleared = KitManager.resetKitForAll(context.getSource().server(), kitName);
        if (cleared < 0) {
            context.getSource().sendFailure(Component.text("Could not save kit reset."));
            return 0;
        }
        context.getSource().sendSuccess(Component.text(
                "Reset kit '" + kitName + "' for " + cleared + " player(s)."), true);
        return 1;
    }

    private static int resetKitPlayer(CommandContext<SyrupCommandSource> context, String name, String playerInput) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        SyrupServer server = context.getSource().server();
        Optional<TargetPlayer> targetOpt = resolvePlayer(server, playerInput);
        if (targetOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        TargetPlayer target = targetOpt.get();
        String kitName = kitOpt.get().name();
        boolean cleared = KitManager.resetKitForPlayer(server, kitName, target.id());
        if (!cleared) {
            context.getSource().sendSuccess(Component.text(
                    target.name() + " had no recorded claim for kit '" + kitName + "'."), false);
            return 1;
        }
        context.getSource().sendSuccess(Component.text(
                "Reset kit '" + kitName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int setCooldown(CommandContext<SyrupCommandSource> context, String name, String cooldownArg) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        Optional<Long> cooldownSeconds = parseCooldownSeconds(cooldownArg);
        if (cooldownSeconds.isEmpty()) {
            context.getSource().sendFailure(Component.text(
                    "Invalid cooldown '" + cooldownArg + "'. Use once, 0, seconds, or a duration like 1h or 7d."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        if (!KitManager.setCooldown(context.getSource().server(), kitName, cooldownSeconds.get())) {
            context.getSource().sendFailure(Component.text("Could not update kit '" + kitName + "'."));
            return 0;
        }
        context.getSource().sendSuccess(Component.text(
                "Updated cooldown for kit '" + kitName + "' to "
                        + KitManager.formatCooldown(cooldownSeconds.get()) + "."), true);
        return 1;
    }

    private static int setAutoGrant(CommandContext<SyrupCommandSource> context, String name, boolean enabled) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        if (!KitManager.setAutoGrant(context.getSource().server(), kitName, enabled)) {
            context.getSource().sendFailure(Component.text("Could not update kit '" + kitName + "'."));
            return 0;
        }
        String state = enabled ? "enabled" : "disabled";
        context.getSource().sendSuccess(Component.text(
                "Auto-grant on join " + state + " for kit '" + kitName + "'."), true);
        return 1;
    }

    private static int claimKit(CommandContext<SyrupCommandSource> context, String name) {
        Optional<SyrupPlayer> maybePlayer = context.getSource().player();
        if (maybePlayer.isEmpty()) {
            context.getSource().sendFailure(Component.text("Only a player can claim a kit."));
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.text("Kit '" + name + "' was not found."));
            return 0;
        }
        String canonicalName = kitOpt.get().name();
        if (!canClaimKit(context.getSource(), canonicalName)) {
            context.getSource().sendFailure(Component.text(
                    "You do not have permission to claim kit '" + canonicalName + "'."));
            return 0;
        }
        KitManager.ClaimResult result = KitManager.claimKit(
                context.getSource().server(), maybePlayer.get(), canonicalName);
        if (!result.granted()) {
            context.getSource().sendFailure(Component.text(result.message()));
            return 0;
        }
        context.getSource().sendSuccess(Component.text(result.message()), false);
        return 1;
    }

    private static boolean canClaimKit(SyrupCommandSource source, String kitName) {
        boolean defaultAllowed = !SyrupEssentialsConfig.get().kits().requirePerKitPermission();
        String sanitized = sanitizePermissionSegment(kitName);
        SyrupCommandRegistrar.Access fallback = defaultAllowed
                ? SyrupCommandRegistrar.Access.EVERYONE
                : SyrupCommandRegistrar.Access.GAME_MASTERS;
        return source.hasPermission("syrup_essentials.give_me_kit." + sanitized, fallback);
    }

    private static String sanitizePermissionSegment(String name) {
        String lower = name.trim().toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-') {
                sb.append(c);
            } else {
                sb.append('_');
            }
        }
        return sb.isEmpty() ? "kit" : sb.toString();
    }

    private static Optional<Long> parseCooldownSeconds(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.of(KitDefinition.ONE_TIME);
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        if (lower.equals("once") || lower.equals("one_time") || lower.equals("onetime") || lower.equals("-1")) {
            return Optional.of(KitDefinition.ONE_TIME);
        }
        if (lower.equals("none") || lower.equals("0")) {
            return Optional.of(0L);
        }
        try {
            long seconds = Long.parseLong(lower);
            return seconds >= 0L ? Optional.of(seconds) : Optional.empty();
        } catch (NumberFormatException ignored) {
        }
        MuteManager.DurationParseResult parsed = MuteManager.parseDurationToken(lower);
        if (parsed.isDurationToken() && parsed.valid() && parsed.durationMs() > 0L) {
            return Optional.of(Math.max(1L, parsed.durationMs() / 1000L));
        }
        return Optional.empty();
    }

    private static Optional<TargetPlayer> resolvePlayer(SyrupServer server, String input) {
        Optional<SyrupPlayer> online = server.player(input);
        if (online.isPresent()) {
            SyrupPlayer player = online.get();
            return Optional.of(new TargetPlayer(player.uuid(), player.name()));
        }
        try {
            UUID parsed = UUID.fromString(input);
            return Optional.of(new TargetPlayer(parsed, parsed.toString()));
        } catch (IllegalArgumentException ignored) {
        }
        return server.cachedProfile(input)
                .map(profile -> new TargetPlayer(profile.uuid(), profile.name()));
    }
}
