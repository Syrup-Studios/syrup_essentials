package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.ServerStatsCounter;
import net.minecraft.stats.Stats;
//? if >=26.3 {
/*import net.minecraft.util.Prediction;
*///?}
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
/*import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
*///?}
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import com.mojang.brigadier.arguments.StringArgumentType;

public final class MiscellaneousCommands {
    private static final Set<UUID> RECORDING_PLAYERS = new HashSet<>();
    private static final Set<UUID> STREAMING_PLAYERS = new HashSet<>();
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("########0.00",
            DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final List<Leaderboard> LEADERBOARDS = List.of(
            new Leaderboard("deaths", stats -> stats.getValue(Stats.CUSTOM.get(Stats.DEATHS)), value -> Long.toString((long) value)),
            new Leaderboard("time_played", stats -> stats.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)), MiscellaneousCommands::formatTime),
            new Leaderboard("deaths_per_hour", stats -> {
                int deaths = stats.getValue(Stats.CUSTOM.get(Stats.DEATHS));
                int time = stats.getValue(Stats.CUSTOM.get(Stats.PLAY_TIME));
                return time < 72000 ? 0 : deaths * 72000.0 / time;
            }, value -> DECIMAL_FORMAT.format(value)),
            new Leaderboard("player_kills", stats -> stats.getValue(Stats.CUSTOM.get(Stats.PLAYER_KILLS)), value -> Long.toString((long) value)),
            new Leaderboard("mob_kills", stats -> stats.getValue(Stats.CUSTOM.get(Stats.MOB_KILLS)), value -> Long.toString((long) value)),
            new Leaderboard("damage_dealt", stats -> stats.getValue(Stats.CUSTOM.get(Stats.DAMAGE_DEALT)) / 10.0, value -> DECIMAL_FORMAT.format(value)),
            new Leaderboard("jumps", stats -> stats.getValue(Stats.CUSTOM.get(Stats.JUMP)), value -> Long.toString((long) value)),
            new Leaderboard("distance_walked", stats -> stats.getValue(Stats.CUSTOM.get(Stats.WALK_ONE_CM)), MiscellaneousCommands::formatDistance),
            new Leaderboard("time_since_death", stats -> stats.getValue(Stats.CUSTOM.get(Stats.TIME_SINCE_DEATH)), MiscellaneousCommands::formatTime)
    );

    private MiscellaneousCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("leaderboard", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().leaderboardEnabled(),
                command -> {
                    command.executes(MiscellaneousCommands::listLeaderboards);
                    for (Leaderboard leaderboard : LEADERBOARDS) {
                        command.then(Commands.literal(leaderboard.name())
                                .executes(context -> showLeaderboard(context, leaderboard)));
                    }
                });
        registrar.command("hat", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().hatEnabled(),
                command -> command.executes(MiscellaneousCommands::swapHat));
        registerNickname(registrar, "nickname");
        registerNickname(registrar, "nick");
        registrar.command("nicknamefor", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().miscellaneous().nicknameforEnabled(),
                command -> command
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> setNickname(context,
                                        EntityArgument.getPlayer(context, "player"), ""))
                                .then(Commands.argument("nickname", StringArgumentType.greedyString())
                                        .executes(context -> setNickname(context,
                                                EntityArgument.getPlayer(context, "player"),
                                                StringArgumentType.getString(context, "nickname"))))));
        registrar.command("recording", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().recordingEnabled(),
                command -> command.executes(context -> toggleStatus(context, true)));
        registrar.command("streaming", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().streamingEnabled(),
                command -> command.executes(context -> toggleStatus(context, false)));
        registrar.command("kickme", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().kickmeEnabled(),
                command -> command.executes(MiscellaneousCommands::kickMe));
        registrar.command("near", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().miscellaneous().near().enabled(),
                command -> command
                        .executes(context -> showNearbyPlayers(context, null))
                        .then(Commands.argument("radius", IntegerArgumentType.integer(1))
                                .executes(context -> showNearbyPlayers(
                                        context, IntegerArgumentType.getInteger(context, "radius")))));
    }

    private static int swapHat(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatableWithFallback(
                    "syrup_essentials.hat.player_only", "Only a player can use this command."));
            return 0;
        }

        ItemStack headItem = player.getItemBySlot(EquipmentSlot.HEAD).copy();
        if (!headItem.isEmpty() && !player.isCreative() && hasBindingCurse(headItem)) {
            context.getSource().sendFailure(Component.translatableWithFallback(
                    "syrup_essentials.hat.binding_curse", "Cannot remove a Curse of Binding item."));
            return 0;
        }

        ItemStack handItem = player.getMainHandItem().copy();
        if (handItem.getCount() > 1) {
            player.setItemSlot(EquipmentSlot.HEAD, handItem.copyWithCount(1));
            player.setItemInHand(InteractionHand.MAIN_HAND, handItem.copyWithCount(handItem.getCount() - 1));
            if (!headItem.isEmpty()) {
                //? if >=26.3 {
                /*player.getInventory().placeItemBackInInventory(headItem, Prediction.SERVER_ONLY);
                *///?} else {
                player.getInventory().placeItemBackInInventory(headItem);
                //?}
            }
        } else {
            player.setItemInHand(InteractionHand.MAIN_HAND, headItem);
            player.setItemSlot(EquipmentSlot.HEAD, handItem);
        }
        return 1;
    }

    private static boolean hasBindingCurse(ItemStack stack) {
        //? if >=1.21.1 {
        /*return EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE);
        *///?} else {
        return EnchantmentHelper.hasBindingCurse(stack);
        //?}
    }

    private static void registerNickname(SyrupCommands.Registrar registrar, String commandName) {
        registrar.command(commandName, SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().nicknameEnabled(),
                command -> command.executes(context -> setNickname(context, ""))
                        .then(Commands.argument("nickname", StringArgumentType.greedyString())
                                .executes(context -> setNickname(context,
                                        StringArgumentType.getString(context, "nickname")))));
    }

    private static int setNickname(CommandContext<CommandSourceStack> context, String nickname) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatableWithFallback(
                    "syrup_essentials.nickname.player_only", "Only a player can set a nickname."));
            return 0;
        }
        return setNickname(context, player, nickname);
    }

    private static int setNickname(CommandContext<CommandSourceStack> context, ServerPlayer player, String nickname) {
        String cleanedNickname = nickname.trim();
        SyrupEssentialsConfig.Miscellaneous misc = SyrupEssentialsConfig.get().miscellaneous();
        int maxLength = misc.nicknameMaxLength();
        if (!cleanedNickname.isEmpty()) {
            if (misc.nicknameAllowFormatting()) {
                if (!misc.nicknameAllowObfuscated() && containsObfuscatedCode(cleanedNickname)) {
                    context.getSource().sendFailure(Component.literal(
                            "Obfuscated (&k) formatting is not allowed in nicknames."));
                    return 0;
                }
                int rawLimit = Math.max(maxLength * 8, 256);
                if (cleanedNickname.length() > rawLimit) {
                    context.getSource().sendFailure(Component.translatableWithFallback(
                            "syrup_essentials.nickname.too_long",
                            "Nickname is too long (maximum %s characters).", maxLength));
                    return 0;
                }
                String visible = formatNickname(cleanedNickname, Style.EMPTY).getString();
                if (visible.isBlank()) {
                    context.getSource().sendFailure(Component.literal("Nickname cannot be empty."));
                    return 0;
                }
                if (visible.length() > maxLength) {
                    context.getSource().sendFailure(Component.translatableWithFallback(
                            "syrup_essentials.nickname.too_long",
                            "Nickname is too long (maximum %s characters).", maxLength));
                    return 0;
                }
            } else if (cleanedNickname.length() > maxLength) {
                context.getSource().sendFailure(Component.translatableWithFallback(
                        "syrup_essentials.nickname.too_long",
                        "Nickname is too long (maximum %s characters).", maxLength));
                return 0;
            }
        }

        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setNickname(cleanedNickname);
        context.getSource().getServer().getPlayerList().broadcastAll(
                new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(
                        net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME,
                        player));
        Component message = cleanedNickname.isBlank()
                ? Component.translatableWithFallback("syrup_essentials.nickname.reset", "Nickname reset.")
                : Component.translatableWithFallback("syrup_essentials.nickname.changed",
                        "Nickname changed to '%s'.", formatNickname(cleanedNickname, Style.EMPTY));
        context.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    /** Parses {@code &} color/style codes and {@code &#RRGGBB} hex colors into a styled nickname component. */
    public static MutableComponent formatNickname(String rawNickname, Style baseStyle) {
        Style safeBase = baseStyle == null ? Style.EMPTY : baseStyle;
        if (rawNickname == null || rawNickname.isEmpty()) {
            return Component.empty().withStyle(safeBase);
        }
        SyrupEssentialsConfig.Miscellaneous misc = SyrupEssentialsConfig.get().miscellaneous();
        if (!misc.nicknameAllowFormatting()) {
            return Component.literal(rawNickname).withStyle(safeBase);
        }
        boolean allowObfuscated = misc.nicknameAllowObfuscated();
        MutableComponent root = Component.empty();
        Style currentStyle = safeBase;
        StringBuilder segment = new StringBuilder();
        int len = rawNickname.length();

        for (int i = 0; i < len; i++) {
            char c = rawNickname.charAt(i);
            if (c == '&' && i + 1 < len) {
                char next = rawNickname.charAt(i + 1);
                if (next == '&') {
                    segment.append('&');
                    i++;
                    continue;
                }
                if (next == '#' && i + 7 < len) {
                    int rgb = parseHexRgb(rawNickname, i + 2);
                    if (rgb >= 0) {
                        if (!segment.isEmpty()) {
                            root.append(Component.literal(segment.toString()).withStyle(currentStyle));
                            segment.setLength(0);
                        }
                        currentStyle = safeBase.withColor(TextColor.fromRgb(rgb));
                        i += 7;
                        continue;
                    }
                }
                ChatFormatting fmt = ChatFormatting.getByCode(Character.toLowerCase(next));
                if (fmt != null && (fmt != ChatFormatting.OBFUSCATED || allowObfuscated)) {
                    if (!segment.isEmpty()) {
                        root.append(Component.literal(segment.toString()).withStyle(currentStyle));
                        segment.setLength(0);
                    }
                    currentStyle = fmt == ChatFormatting.RESET
                            ? safeBase
                            : currentStyle.applyLegacyFormat(fmt);
                    i++;
                    continue;
                }
            }
            segment.append(c);
        }

        if (!segment.isEmpty()) {
            root.append(Component.literal(segment.toString()).withStyle(currentStyle));
        }
        return root;
    }

    private static boolean containsObfuscatedCode(String rawNickname) {
        int len = rawNickname.length();
        for (int i = 0; i < len - 1; i++) {
            if (rawNickname.charAt(i) == '&') {
                char next = rawNickname.charAt(i + 1);
                if (next == '&') {
                    i++;
                    continue;
                }
                if (next == 'k' || next == 'K') {
                    return true;
                }
            }
        }
        return false;
    }

    private static int parseHexRgb(String text, int start) {
        int value = 0;
        for (int i = start; i < start + 6; i++) {
            int digit = Character.digit(text.charAt(i), 16);
            if (digit < 0) {
                return -1;
            }
            value = (value << 4) | digit;
        }
        return value;
    }

    private static int toggleStatus(CommandContext<CommandSourceStack> context, boolean recording) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.literal("Only a player can use this command."));
            return 0;
        }
        Set<UUID> players = recording ? RECORDING_PLAYERS : STREAMING_PLAYERS;
        boolean enabled;
        if (players.remove(player.getUUID())) {
            enabled = false;
        } else {
            players.add(player.getUUID());
            enabled = true;
        }
        String status = recording ? "recording" : "streaming";
        Component message = Component.translatableWithFallback("syrup_essentials." + status + ".status",
                "%s is %s %s.", player.getDisplayName(), enabled ? "now" : "no longer", status);
        context.getSource().getServer().getPlayerList().getPlayers()
                .forEach(recipient -> recipient.sendSystemMessage(message));
        context.getSource().getServer().getPlayerList().broadcastAll(
                new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(
                        net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME,
                        player));
        return 1;
    }

    public static boolean isRecording(UUID playerId) {
        return RECORDING_PLAYERS.contains(playerId);
    }

    public static boolean isStreaming(UUID playerId) {
        return STREAMING_PLAYERS.contains(playerId);
    }

    public static Component decoratePlayerName(UUID playerId, Component name) {
        if (isRecording(playerId)) {
            name = Component.literal("[REC] ").withStyle(ChatFormatting.RED).append(name);
        }
        if (isStreaming(playerId)) {
            name = Component.literal("[LIVE] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(name);
        }
        return name;
    }

    public static void clearStatuses(UUID playerId) {
        RECORDING_PLAYERS.remove(playerId);
        STREAMING_PLAYERS.remove(playerId);
    }

    public static void clearAllStatuses() {
        RECORDING_PLAYERS.clear();
        STREAMING_PLAYERS.clear();
    }

    private record NearbyPlayer(String displayName, double distanceSq) {
    }

    private static int showNearbyPlayers(CommandContext<CommandSourceStack> context, @Nullable Integer requestedRadius) {
        SyrupEssentialsConfig.Near nearConfig = SyrupEssentialsConfig.get().miscellaneous().near();
        int maxRadius = nearConfig.maxRadius();
        if (requestedRadius != null && requestedRadius > maxRadius) {
            context.getSource().sendFailure(Component.literal(
                    "Radius cannot exceed " + maxRadius + " blocks."));
            return 0;
        }
        int radius = requestedRadius != null ? requestedRadius : Math.min(nearConfig.defaultRadius(), maxRadius);
        double maxDistSq = (double) radius * (double) radius;

        ServerPlayer caller = context.getSource().getPlayer();
        ServerLevel level = context.getSource().getLevel();
        Vec3 origin = context.getSource().getPosition();
        boolean includeSpectators = caller == null || caller.isSpectator();

        List<NearbyPlayer> nearby = new ArrayList<>();
        for (ServerPlayer candidate : level.players()) {
            if (caller != null && candidate.getUUID().equals(caller.getUUID())) {
                continue;
            }
            if (!includeSpectators && candidate.isSpectator()) {
                continue;
            }
            double distSq = candidate.position().distanceToSqr(origin);
            if (distSq <= maxDistSq) {
                nearby.add(new NearbyPlayer(candidate.getDisplayName().getString(), distSq));
            }
        }

        if (nearby.isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal("No players found within " + radius + " blocks."), false);
            return 1;
        }

        nearby.sort(Comparator.comparingDouble(NearbyPlayer::distanceSq)
                .thenComparing(NearbyPlayer::displayName, String.CASE_INSENSITIVE_ORDER));
        String list = nearby.stream()
                .map(entry -> entry.displayName() + " (" + Math.round(Math.sqrt(entry.distanceSq())) + "m)")
                .collect(Collectors.joining(", "));
        String summary = "Nearby players within " + radius + " blocks (" + nearby.size() + "): " + list;
        context.getSource().sendSuccess(() -> Component.literal(summary), false);
        return nearby.size();
    }

    private static int kickMe(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.literal("Only a player can use this command."));
            return 0;
        }
        player.connection.disconnect(Component.literal("You disconnected yourself."));
        return 1;
    }

    private static int showLeaderboard(CommandContext<CommandSourceStack> context, Leaderboard leaderboard) {
        var server = context.getSource().getServer();
        File statsDirectory = server.getWorldPath(LevelResource.PLAYER_STATS_DIR).toFile();
        File[] files = statsDirectory.listFiles((directory, name) -> name.endsWith(".json"));
        context.getSource().sendSuccess(() -> Component.translatableWithFallback(
                "syrup_essentials.leaderboard.title", "Leaderboard [ %s ]",
                leaderboard.name().replace('_', ' ')), false);
        if (files == null) files = new File[0];

        List<LeaderboardRow> rows = new ArrayList<>();
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (File file : files) {
            try {
                UUID playerId = UUID.fromString(file.getName().substring(0, file.getName().length() - 5));
                ServerPlayer online = server.getPlayerList().getPlayer(playerId);
                ServerStatsCounter stats = online == null ? readStats(server, file.toPath()) : online.getStats();
                double value = leaderboard.value().applyAsDouble(stats);
                if (!Double.isFinite(value) || value == 0) {
                    continue;
                }
                String name = online == null ? playerId.toString()
                        : online.getDisplayName().getString();
                PlayerData saved = DataManager.getSavedPlayerData(server, playerId).orElse(null);
                if (saved != null && saved.getNickname() != null && !saved.getNickname().isBlank()) {
                    name = formatNickname(saved.getNickname(), Style.EMPTY).getString();
                } else if (saved != null) {
                    name = saved.getPlayerName();
                }
                rows.add(new LeaderboardRow(playerId, name, value, leaderboard.format().apply(value)));
                seen.add(playerId);
            } catch (Exception exception) {
                net.syrupstudios.syrupessentials.SyrupEssentials.LOGGER.debug(
                        "Could not read leaderboard stats file {}", file, exception);
            }
        }
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (seen.add(online.getUUID())) {
                double value = leaderboard.value().applyAsDouble(online.getStats());
                if (Double.isFinite(value) && value != 0) {
                    rows.add(new LeaderboardRow(online.getUUID(), online.getDisplayName().getString(), value,
                            leaderboard.format().apply(value)));
                }
            }
        }
        rows.sort(Comparator.comparingDouble(LeaderboardRow::value).reversed());
        if (rows.isEmpty()) {
            context.getSource().sendSuccess(() -> Component.translatableWithFallback(
                    "syrup_essentials.leaderboard.empty", "No data.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        UUID callerId = context.getSource().getPlayer() == null ? null : context.getSource().getPlayer().getUUID();
        for (int i = 0; i < Math.min(20, rows.size()); i++) {
            LeaderboardRow row = rows.get(i);
            int rank = i + 1;
            ChatFormatting rankColor = rank == 1 ? ChatFormatting.GOLD
                    : rank == 2 ? ChatFormatting.AQUA : rank == 3 ? ChatFormatting.RED : ChatFormatting.GRAY;
            Component line = Component.literal(String.format(Locale.ROOT, "#%02d ", rank)).withStyle(rankColor)
                    .append(Component.literal(row.name()).withStyle(row.playerId().equals(callerId)
                            ? ChatFormatting.GREEN : ChatFormatting.YELLOW))
                    .append(Component.literal(": " + row.formattedValue()).withStyle(ChatFormatting.WHITE));
            context.getSource().sendSuccess(() -> line, false);
        }
        return rows.size();
    }

    private static String formatTime(double ticks) {
        double seconds = ticks / 20;
        double minutes = seconds / 60;
        double hours = minutes / 60;
        double days = hours / 24;
        double years = days / 365;
        if (years > 0.5) return DECIMAL_FORMAT.format(years) + " y";
        if (days > 0.5) return DECIMAL_FORMAT.format(days) + " d";
        if (hours > 0.5) return DECIMAL_FORMAT.format(hours) + " h";
        return minutes > 0.5 ? DECIMAL_FORMAT.format(minutes) + " m" : DECIMAL_FORMAT.format(seconds) + " s";
    }

    private static int listLeaderboards(CommandContext<CommandSourceStack> context) {
        String options = LEADERBOARDS.stream().map(Leaderboard::name).collect(java.util.stream.Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.translatableWithFallback(
                "syrup_essentials.leaderboard.options", "Available leaderboards: %s", options), false);
        return 1;
    }

    private static ServerStatsCounter readStats(net.minecraft.server.MinecraftServer server, Path path) {
        //? if >=1.21.11 {
        /*return new ServerStatsCounter(server, path);
        *///?} else {
        return new ServerStatsCounter(server, path.toFile());
        //?}
    }

    private static String formatDistance(double centimeters) {
        double meters = centimeters / 100;
        double kilometers = meters / 1000;
        if (kilometers > 0.5) return DECIMAL_FORMAT.format(kilometers) + " km";
        return meters > 0.5 ? DECIMAL_FORMAT.format(meters) + " m" : DECIMAL_FORMAT.format(centimeters) + " cm";
    }

    private record Leaderboard(String name, ToDoubleFunction<ServerStatsCounter> value,
                               java.util.function.DoubleFunction<String> format) {
    }

    private record LeaderboardRow(UUID playerId, String name, double value, String formattedValue) {
    }
}
