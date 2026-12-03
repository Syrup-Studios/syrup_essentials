package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.KitDefinition;
import net.syrupstudios.syrupessentials.util.KitManager;
import net.syrupstudios.syrupessentials.util.MuteManager;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syruplibrary.loaders.Platform;

import java.util.ArrayList;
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
    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("kit", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().kits().enabled(),
                command -> command
                        .then(Commands.literal("list")
                                .executes(KitCommands::listKits))
                        .then(Commands.literal("show")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> showKit(context, StringArgumentType.getString(context, "name")))))
                        .then(Commands.literal("create_from_player_inv")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(context -> createFromInventory(
                                                context, StringArgumentType.getString(context, "name"), "once", false))
                                        .then(Commands.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> createFromInventory(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"),
                                                        false)))))
                        .then(Commands.literal("create_from_player_hotbar")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .executes(context -> createFromInventory(
                                                context, StringArgumentType.getString(context, "name"), "once", true))
                                        .then(Commands.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> createFromInventory(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"),
                                                        true)))))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> deleteKit(context, StringArgumentType.getString(context, "name")))))
                        .then(Commands.literal("give")
                                .then(Commands.argument("players", EntityArgument.players())
                                        .then(Commands.argument("name", StringArgumentType.word())
                                                .suggests(KitCommands::suggestKitNames)
                                                .executes(KitCommands::giveKit))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> resetKitAll(context, StringArgumentType.getString(context, "name")))
                                        .then(Commands.argument("player", StringArgumentType.word())
                                                .suggests(KitCommands::suggestOnlinePlayers)
                                                .executes(context -> resetKitPlayer(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "player"))))))
                        .then(Commands.literal("reset_cooldown")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .executes(context -> resetKitAll(context, StringArgumentType.getString(context, "name")))
                                        .then(Commands.argument("player", StringArgumentType.word())
                                                .suggests(KitCommands::suggestOnlinePlayers)
                                                .executes(context -> resetKitPlayer(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "player"))))))
                        .then(Commands.literal("cooldown")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .then(Commands.argument("cooldown", StringArgumentType.word())
                                                .suggests(KitCommands::suggestCooldowns)
                                                .executes(context -> setCooldown(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        StringArgumentType.getString(context, "cooldown"))))))
                        .then(Commands.literal("autogrant")
                                .then(Commands.argument("name", StringArgumentType.word())
                                        .suggests(KitCommands::suggestKitNames)
                                        .then(Commands.argument("enabled", BoolArgumentType.bool())
                                                .executes(context -> setAutoGrant(
                                                        context,
                                                        StringArgumentType.getString(context, "name"),
                                                        BoolArgumentType.getBool(context, "enabled")))))));

        registrar.command("give_me_kit", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().kits().enabled(),
                command -> command.then(Commands.argument("name", StringArgumentType.word())
                        .suggests(KitCommands::suggestClaimableKits)
                        .executes(context -> claimKit(context, StringArgumentType.getString(context, "name")))));
    }

    private static CompletableFuture<Suggestions> suggestKitNames(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = KitManager.listKits().stream().map(KitDefinition::name).toList();
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestClaimableKits(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        CommandSourceStack source = context.getSource();
        List<String> names = KitManager.listKits().stream()
                .map(KitDefinition::name)
                .filter(name -> canClaimKit(source, name))
                .toList();
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestCooldowns(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        return SharedSuggestionProvider.suggest(COOLDOWN_SUGGESTIONS, builder);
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

    private static int listKits(CommandContext<CommandSourceStack> context) {
        List<KitDefinition> kits = KitManager.listKits();
        if (kits.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.literal("No kits have been created."), false);
            return 1;
        }
        context.getSource().sendSuccess(() -> Component.literal("Kits (" + kits.size() + "):"), false);
        for (KitDefinition kit : kits) {
            String autoTag = kit.autoGrant() ? " [auto]" : "";
            String line = "- " + kit.name() + " (" + kit.items().size() + " items, "
                    + KitManager.formatCooldown(kit.cooldownSeconds()) + ")" + autoTag;
            context.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return kits.size();
    }

    private static int showKit(CommandContext<CommandSourceStack> context, String name) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        String header = "Kit '" + kit.name() + "' (" + KitManager.formatCooldown(kit.cooldownSeconds())
                + (kit.autoGrant() ? ", auto-grant" : "") + "):";
        context.getSource().sendSuccess(() -> Component.literal(header), false);
        for (ItemStack item : kit.items()) {
            String line = "- " + item.getCount() + "x " + item.getHoverName().getString();
            context.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return 1;
    }

    private static int createFromInventory(
            CommandContext<CommandSourceStack> context,
            String name,
            String cooldownArg,
            boolean hotbarOnly
    ) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.literal("Only a player can create a kit from inventory."));
            return 0;
        }
        Optional<Long> cooldownSeconds = parseCooldownSeconds(cooldownArg);
        if (cooldownSeconds.isEmpty()) {
            context.getSource().sendFailure(Component.literal(
                    "Invalid cooldown '" + cooldownArg + "'. Use once, 0, seconds, or a duration like 1h or 7d."));
            return 0;
        }

        List<ItemStack> items = new ArrayList<>();
        int size = hotbarOnly
                ? Math.min(9, player.getInventory().getContainerSize())
                : player.getInventory().getContainerSize();
        for (int i = 0; i < size; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                items.add(stack.copy());
            }
        }
        if (items.isEmpty()) {
            context.getSource().sendFailure(Component.literal(
                    hotbarOnly ? "Your hotbar is empty." : "Your inventory is empty."));
            return 0;
        }

        boolean autoGrant = KitManager.getKit(name).map(KitDefinition::autoGrant).orElse(false);
        KitDefinition definition = new KitDefinition(name, cooldownSeconds.get(), autoGrant, items);
        if (!KitManager.putKit(context.getSource().getServer(), definition)) {
            context.getSource().sendFailure(Component.literal("Could not save kit '" + name + "'."));
            return 0;
        }
        String summary = "Saved kit '" + name + "' with " + items.size() + " item stack(s) ("
                + KitManager.formatCooldown(cooldownSeconds.get()) + ").";
        context.getSource().sendSuccess(() -> Component.literal(summary), true);
        return 1;
    }

    private static int deleteKit(CommandContext<CommandSourceStack> context, String name) {
        Optional<KitDefinition> existing = KitManager.getKit(name);
        if (existing.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        if (!KitManager.deleteKit(context.getSource().getServer(), existing.get().name())) {
            context.getSource().sendFailure(Component.literal("Could not delete kit '" + existing.get().name() + "'."));
            return 0;
        }
        String deletedName = existing.get().name();
        context.getSource().sendSuccess(() -> Component.literal("Deleted kit '" + deletedName + "'."), true);
        return 1;
    }

    private static int giveKit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(context, "players");
        String name = StringArgumentType.getString(context, "name");
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        KitDefinition kit = kitOpt.get();
        MinecraftServer server = context.getSource().getServer();
        if (targets.size() == 1) {
            ServerPlayer target = targets.iterator().next();
            KitManager.ClaimResult result = KitManager.claimKit(server, target, kit.name());
            if (!result.granted()) {
                context.getSource().sendFailure(Component.literal(
                        target.getName().getString() + " cannot receive kit '" + kit.name() + "': " + result.message()));
                return 0;
            }
            target.sendSystemMessage(Component.literal("You received kit '" + kit.name() + "'."));
            context.getSource().sendSuccess(() -> Component.literal(
                    "Gave kit '" + kit.name() + "' to " + target.getName().getString() + "."), true);
            return 1;
        }

        int granted = 0;
        int skipped = 0;
        for (ServerPlayer target : targets) {
            KitManager.ClaimResult result = KitManager.claimKit(server, target, kit.name());
            if (result.granted()) {
                granted++;
                target.sendSystemMessage(Component.literal("You received kit '" + kit.name() + "'."));
            } else {
                skipped++;
            }
        }
        if (granted == 0) {
            context.getSource().sendFailure(Component.literal(
                    "No players were eligible to receive kit '" + kit.name() + "'."));
            return 0;
        }
        int finalGranted = granted;
        int finalSkipped = skipped;
        String summary = finalSkipped > 0
                ? "Gave kit '" + kit.name() + "' to " + finalGranted + " player(s) ("
                        + finalSkipped + " skipped due to cooldown or prior claim)."
                : "Gave kit '" + kit.name() + "' to " + finalGranted + " player(s).";
        context.getSource().sendSuccess(() -> Component.literal(summary), true);
        return finalGranted;
    }

    private static int resetKitAll(CommandContext<CommandSourceStack> context, String name) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        int cleared = KitManager.resetKitForAll(context.getSource().getServer(), kitName);
        if (cleared < 0) {
            context.getSource().sendFailure(Component.literal("Could not save kit reset."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(
                "Reset kit '" + kitName + "' for " + cleared + " player(s)."), true);
        return 1;
    }

    private static int resetKitPlayer(CommandContext<CommandSourceStack> context, String name, String playerInput) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        MinecraftServer server = context.getSource().getServer();
        Optional<TargetPlayer> targetOpt = resolvePlayer(server, playerInput);
        if (targetOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
            return 0;
        }
        TargetPlayer target = targetOpt.get();
        String kitName = kitOpt.get().name();
        boolean cleared = KitManager.resetKitForPlayer(server, kitName, target.id());
        if (!cleared) {
            context.getSource().sendSuccess(() -> Component.literal(
                    target.name() + " had no recorded claim for kit '" + kitName + "'."), false);
            return 1;
        }
        context.getSource().sendSuccess(() -> Component.literal(
                "Reset kit '" + kitName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int setCooldown(CommandContext<CommandSourceStack> context, String name, String cooldownArg) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        Optional<Long> cooldownSeconds = parseCooldownSeconds(cooldownArg);
        if (cooldownSeconds.isEmpty()) {
            context.getSource().sendFailure(Component.literal(
                    "Invalid cooldown '" + cooldownArg + "'. Use once, 0, seconds, or a duration like 1h or 7d."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        if (!KitManager.setCooldown(context.getSource().getServer(), kitName, cooldownSeconds.get())) {
            context.getSource().sendFailure(Component.literal("Could not update kit '" + kitName + "'."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(
                "Updated cooldown for kit '" + kitName + "' to "
                        + KitManager.formatCooldown(cooldownSeconds.get()) + "."), true);
        return 1;
    }

    private static int setAutoGrant(CommandContext<CommandSourceStack> context, String name, boolean enabled) {
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        String kitName = kitOpt.get().name();
        if (!KitManager.setAutoGrant(context.getSource().getServer(), kitName, enabled)) {
            context.getSource().sendFailure(Component.literal("Could not update kit '" + kitName + "'."));
            return 0;
        }
        String state = enabled ? "enabled" : "disabled";
        context.getSource().sendSuccess(() -> Component.literal(
                "Auto-grant on join " + state + " for kit '" + kitName + "'."), true);
        return 1;
    }

    private static int claimKit(CommandContext<CommandSourceStack> context, String name) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.literal("Only a player can claim a kit."));
            return 0;
        }
        Optional<KitDefinition> kitOpt = KitManager.getKit(name);
        if (kitOpt.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Kit '" + name + "' was not found."));
            return 0;
        }
        String canonicalName = kitOpt.get().name();
        if (!canClaimKit(context.getSource(), canonicalName)) {
            context.getSource().sendFailure(Component.literal(
                    "You do not have permission to claim kit '" + canonicalName + "'."));
            return 0;
        }
        KitManager.ClaimResult result = KitManager.claimKit(context.getSource().getServer(), player, canonicalName);
        if (!result.granted()) {
            context.getSource().sendFailure(Component.literal(result.message()));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(result.message()), false);
        return 1;
    }

    private static boolean canClaimKit(CommandSourceStack source, String kitName) {
        boolean defaultAllowed = !SyrupEssentialsConfig.get().kits().requirePerKitPermission();
        String sanitized = sanitizePermissionSegment(kitName);
        try {
            return Platform.INSTANCE.commandPermission("syrup_essentials", "give_me_kit." + sanitized, defaultAllowed)
                    .test(source);
        } catch (RuntimeException ignored) {
            if (defaultAllowed) {
                return true;
            }
            return Platform.INSTANCE.commandPermission("syrup_essentials", "command.kit", false).test(source);
        }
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

    private static Optional<TargetPlayer> resolvePlayer(MinecraftServer server, String input) {
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            String name = online.getName().getString();
            if (name.equalsIgnoreCase(input)) {
                return Optional.of(new TargetPlayer(online.getUUID(), name));
            }
        }
        try {
            UUID parsed = UUID.fromString(input);
            return Optional.of(new TargetPlayer(parsed, parsed.toString()));
        } catch (IllegalArgumentException ignored) {
        }
        //? if >=1.21.11 {
        /*return server.services().nameToIdCache().get(input)
                .map(profile -> new TargetPlayer(profile.id(), profile.name()));
        *///?} else {
        var cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(input)
                .map(profile -> new TargetPlayer(profile.getId(), profile.getName()));
        //?}
    }
}
