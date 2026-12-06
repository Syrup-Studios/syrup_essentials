package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.PlayerNameLookup;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.command.SyrupSuggestions;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.inventory.SyrupHatResult;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.TextComponent;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.NamedTextColor;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.Style;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.TextColor;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.TextDecoration;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Player nickname, status, leaderboard, proximity, and self-disconnect commands. */
public final class MiscellaneousCommands {
    private static final Set<UUID> RECORDING_PLAYERS = new HashSet<>();
    private static final Set<UUID> STREAMING_PLAYERS = new HashSet<>();
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("########0.00",
            DecimalFormatSymbols.getInstance(Locale.ROOT));
    private static final List<Leaderboard> LEADERBOARDS = List.of(
            singleStat("deaths", "minecraft:deaths", v -> v, value -> Long.toString((long) value)),
            singleStat("time_played", "minecraft:play_time", v -> v, MiscellaneousCommands::formatTime),
            new Leaderboard("deaths_per_hour", server -> {
                Map<UUID, Integer> deaths = server.readCustomStats("minecraft:deaths");
                Map<UUID, Integer> playTime = server.readCustomStats("minecraft:play_time");
                Map<UUID, Double> result = new java.util.HashMap<>();
                for (Map.Entry<UUID, Integer> entry : deaths.entrySet()) {
                    int deathCount = entry.getValue();
                    int time = playTime.getOrDefault(entry.getKey(), 0);
                    double rate = time < 72000 ? 0 : deathCount * 72000.0 / time;
                    if (Double.isFinite(rate) && rate != 0) {
                        result.put(entry.getKey(), rate);
                    }
                }
                return result;
            }, DECIMAL_FORMAT::format),
            singleStat("player_kills", "minecraft:player_kills", v -> v, value -> Long.toString((long) value)),
            singleStat("mob_kills", "minecraft:mob_kills", v -> v, value -> Long.toString((long) value)),
            singleStat("damage_dealt", "minecraft:damage_dealt", v -> v / 10.0, DECIMAL_FORMAT::format),
            singleStat("jumps", "minecraft:jump", v -> v, value -> Long.toString((long) value)),
            singleStat("distance_walked", "minecraft:walk_one_cm", v -> v, MiscellaneousCommands::formatDistance),
            singleStat("time_since_death", "minecraft:time_since_death", v -> v, MiscellaneousCommands::formatTime)
    );
    private static final List<String> LEADERBOARD_NAMES = LEADERBOARDS.stream()
            .map(Leaderboard::name)
            .toList();

    private MiscellaneousCommands() {
    }

    /** Registers miscellaneous player commands. */
    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("leaderboard", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().leaderboardEnabled(),
                command -> command
                        .executes(MiscellaneousCommands::listLeaderboards)
                        .then(SyrupCommandBuilders.argument("stat", StringArgumentType.word())
                                .suggests((context, builder) -> SyrupSuggestions.suggest(LEADERBOARD_NAMES, builder))
                                .executes(context -> showLeaderboard(
                                        context, StringArgumentType.getString(context, "stat")))));
        registrar.command("hat", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().hatEnabled(),
                command -> command.executes(MiscellaneousCommands::swapHat));
        registerNickname(registrar, "nickname");
        registerNickname(registrar, "nick");
        registrar.command("nicknamefor", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().miscellaneous().nicknameforEnabled(),
                command -> command
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(context -> setNickname(context,
                                        SyrupArguments.getPlayer(context, "player"), ""))
                                .then(SyrupCommandBuilders.argument("nickname", StringArgumentType.greedyString())
                                        .executes(context -> setNickname(context,
                                                SyrupArguments.getPlayer(context, "player"),
                                                StringArgumentType.getString(context, "nickname"))))));
        registrar.command("recording", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().recordingEnabled(),
                command -> command.executes(context -> toggleStatus(context, true)));
        registrar.command("streaming", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().streamingEnabled(),
                command -> command.executes(context -> toggleStatus(context, false)));
        registrar.command("kickme", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().kickmeEnabled(),
                command -> command.executes(MiscellaneousCommands::kickMe));
        registrar.command("near", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().miscellaneous().near().enabled(),
                command -> command
                        .executes(context -> showNearbyPlayers(context, null))
                        .then(SyrupCommandBuilders.argument("radius", IntegerArgumentType.integer(1))
                                .executes(context -> showNearbyPlayers(
                                        context, IntegerArgumentType.getInteger(context, "radius")))));
    }

    private static int swapHat(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = context.getSource().player();
        if (player.isEmpty()) {
            context.getSource().sendFailure(Component.translatable()
                    .key("syrup_essentials.hat.player_only")
                    .fallback("Only a player can use this command.")
                    .build());
            return 0;
        }
        SyrupHatResult result = player.get().equipMainHandAsHat();
        return switch (result) {
            case SUCCESS -> 1;
            case EMPTY_HAND -> {
                context.getSource().sendFailure(Component.translatable()
                        .key("syrup_essentials.hat.empty_hand")
                        .fallback("Hold an item in your main hand to wear it as a hat.")
                        .build());
                yield 0;
            }
            case BINDING_CURSE -> {
                context.getSource().sendFailure(Component.translatable()
                        .key("syrup_essentials.hat.binding_curse")
                        .fallback("Cannot remove a Curse of Binding item.")
                        .build());
                yield 0;
            }
        };
    }

    private static void registerNickname(SyrupCommandRegistrar registrar, String commandName) {
        registrar.command(commandName, SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().miscellaneous().nicknameEnabled(),
                command -> command.executes(context -> setNickname(context, ""))
                        .then(SyrupCommandBuilders.argument("nickname", StringArgumentType.greedyString())
                                .executes(context -> setNickname(context,
                                        StringArgumentType.getString(context, "nickname")))));
    }

    private static int setNickname(CommandContext<SyrupCommandSource> context, String nickname) {
        Optional<SyrupPlayer> player = context.getSource().player();
        if (player.isEmpty()) {
            context.getSource().sendFailure(Component.translatable()
                    .key("syrup_essentials.nickname.player_only")
                    .fallback("Only a player can set a nickname.")
                    .build());
            return 0;
        }
        return setNickname(context, player.get(), nickname);
    }

    private static int setNickname(CommandContext<SyrupCommandSource> context, SyrupPlayer player, String nickname) {
        String cleanedNickname = nickname.trim();
        SyrupEssentialsConfig.Miscellaneous misc = SyrupEssentialsConfig.get().miscellaneous();
        int maxLength = misc.nicknameMaxLength();
        if (!cleanedNickname.isEmpty()) {
            if (misc.nicknameAllowFormatting()) {
                if (!misc.nicknameAllowObfuscated() && containsObfuscatedCode(cleanedNickname)) {
                    context.getSource().sendFailure(Component.text(
                            "Obfuscated (&k) formatting is not allowed in nicknames."));
                    return 0;
                }
                int rawLimit = Math.max(maxLength * 8, 256);
                if (cleanedNickname.length() > rawLimit) {
                    context.getSource().sendFailure(tooLongMessage(maxLength));
                    return 0;
                }
                String visible = plainText(formatNickname(cleanedNickname));
                if (visible.isBlank()) {
                    context.getSource().sendFailure(Component.text("Nickname cannot be empty."));
                    return 0;
                }
                if (visible.length() > maxLength) {
                    context.getSource().sendFailure(tooLongMessage(maxLength));
                    return 0;
                }
            } else if (cleanedNickname.length() > maxLength) {
                context.getSource().sendFailure(tooLongMessage(maxLength));
                return 0;
            }
        }

        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setNickname(cleanedNickname);
        player.refreshDisplayName();
        Component message = cleanedNickname.isBlank()
                ? Component.translatable()
                        .key("syrup_essentials.nickname.reset")
                        .fallback("Nickname reset.")
                        .build()
                : Component.translatable()
                        .key("syrup_essentials.nickname.changed")
                        .fallback("Nickname changed to '%s'.")
                        .arguments(formatNickname(cleanedNickname))
                        .build();
        context.getSource().sendSuccess(message, false);
        return 1;
    }

    private static String plainText(Component component) {
        StringBuilder sb = new StringBuilder();
        appendPlainText(sb, component);
        return sb.toString();
    }

    private static void appendPlainText(StringBuilder sb, Component component) {
        if (component instanceof TextComponent text) {
            sb.append(text.content());
        }
        for (Component child : component.children()) {
            appendPlainText(sb, child);
        }
    }

    private static Component tooLongMessage(int maxLength) {
        return Component.translatable()
                .key("syrup_essentials.nickname.too_long")
                .fallback("Nickname is too long (maximum %s characters).")
                .arguments(Component.text(maxLength))
                .build();
    }

    /** Parses {@code &} color/style codes and {@code &#RRGGBB} hex colors into a styled nickname component. */
    public static Component formatNickname(String rawNickname) {
        return formatNickname(rawNickname, Style.empty());
    }

    /** Parses {@code &} color/style codes and {@code &#RRGGBB} hex colors into a styled nickname component. */
    public static Component formatNickname(String rawNickname, Style baseStyle) {
        Style safeBase = baseStyle == null ? Style.empty() : baseStyle;
        if (rawNickname == null || rawNickname.isEmpty()) {
            return Component.empty().style(safeBase);
        }
        SyrupEssentialsConfig.Miscellaneous misc = SyrupEssentialsConfig.get().miscellaneous();
        if (!misc.nicknameAllowFormatting()) {
            return Component.text(rawNickname, safeBase);
        }
        boolean allowObfuscated = misc.nicknameAllowObfuscated();
        TextComponent.Builder root = Component.text();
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
                            root.append(Component.text(segment.toString(), currentStyle));
                            segment.setLength(0);
                        }
                        currentStyle = safeBase.color(TextColor.color(rgb));
                        i += 7;
                        continue;
                    }
                }
                char code = Character.toLowerCase(next);
                if (code == 'r') {
                    if (!segment.isEmpty()) {
                        root.append(Component.text(segment.toString(), currentStyle));
                        segment.setLength(0);
                    }
                    currentStyle = safeBase;
                    i++;
                    continue;
                }
                NamedTextColor color = legacyColor(code);
                if (color != null) {
                    if (!segment.isEmpty()) {
                        root.append(Component.text(segment.toString(), currentStyle));
                        segment.setLength(0);
                    }
                    currentStyle = safeBase.color(color);
                    i++;
                    continue;
                }
                TextDecoration decoration = legacyDecoration(code);
                if (decoration != null && (decoration != TextDecoration.OBFUSCATED || allowObfuscated)) {
                    if (!segment.isEmpty()) {
                        root.append(Component.text(segment.toString(), currentStyle));
                        segment.setLength(0);
                    }
                    currentStyle = currentStyle.decorate(decoration);
                    i++;
                    continue;
                }
            }
            segment.append(c);
        }

        if (!segment.isEmpty()) {
            root.append(Component.text(segment.toString(), currentStyle));
        }
        return root.build();
    }

    private static NamedTextColor legacyColor(char code) {
        return switch (code) {
            case '0' -> NamedTextColor.BLACK;
            case '1' -> NamedTextColor.DARK_BLUE;
            case '2' -> NamedTextColor.DARK_GREEN;
            case '3' -> NamedTextColor.DARK_AQUA;
            case '4' -> NamedTextColor.DARK_RED;
            case '5' -> NamedTextColor.DARK_PURPLE;
            case '6' -> NamedTextColor.GOLD;
            case '7' -> NamedTextColor.GRAY;
            case '8' -> NamedTextColor.DARK_GRAY;
            case '9' -> NamedTextColor.BLUE;
            case 'a' -> NamedTextColor.GREEN;
            case 'b' -> NamedTextColor.AQUA;
            case 'c' -> NamedTextColor.RED;
            case 'd' -> NamedTextColor.LIGHT_PURPLE;
            case 'e' -> NamedTextColor.YELLOW;
            case 'f' -> NamedTextColor.WHITE;
            default -> null;
        };
    }

    private static TextDecoration legacyDecoration(char code) {
        return switch (code) {
            case 'k' -> TextDecoration.OBFUSCATED;
            case 'l' -> TextDecoration.BOLD;
            case 'm' -> TextDecoration.STRIKETHROUGH;
            case 'n' -> TextDecoration.UNDERLINED;
            case 'o' -> TextDecoration.ITALIC;
            default -> null;
        };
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

    private static int toggleStatus(CommandContext<SyrupCommandSource> context, boolean recording) {
        Optional<SyrupPlayer> maybePlayer = context.getSource().player();
        if (maybePlayer.isEmpty()) {
            context.getSource().sendFailure(Component.text("Only a player can use this command."));
            return 0;
        }
        SyrupPlayer player = maybePlayer.get();
        Set<UUID> players = recording ? RECORDING_PLAYERS : STREAMING_PLAYERS;
        boolean enabled;
        if (players.remove(player.uuid())) {
            enabled = false;
        } else {
            players.add(player.uuid());
            enabled = true;
        }
        String status = recording ? "recording" : "streaming";
        Component message = Component.translatable()
                .key("syrup_essentials." + status + ".status")
                .fallback("%s is %s %s.")
                .arguments(player.displayName(), Component.text(enabled ? "now" : "no longer"), Component.text(status))
                .build();
        player.server().broadcast(message);
        player.refreshDisplayName();
        return 1;
    }

    public static boolean isRecording(UUID playerId) {
        return RECORDING_PLAYERS.contains(playerId);
    }

    public static boolean isStreaming(UUID playerId) {
        return STREAMING_PLAYERS.contains(playerId);
    }

    /** Returns the combined {@code [LIVE] } / {@code [REC] } display-name prefix, if any status is active. */
    public static Optional<Component> statusPrefix(UUID playerId) {
        boolean recording = isRecording(playerId);
        boolean streaming = isStreaming(playerId);
        if (!recording && !streaming) {
            return Optional.empty();
        }
        TextComponent.Builder builder = Component.text();
        if (streaming) {
            builder.append(Component.text("[LIVE] ", NamedTextColor.LIGHT_PURPLE));
        }
        if (recording) {
            builder.append(Component.text("[REC] ", NamedTextColor.RED));
        }
        return Optional.of(builder.build());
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

    private static int showNearbyPlayers(CommandContext<SyrupCommandSource> context, Integer requestedRadius) {
        SyrupEssentialsConfig.Near nearConfig = SyrupEssentialsConfig.get().miscellaneous().near();
        int maxRadius = nearConfig.maxRadius();
        if (requestedRadius != null && requestedRadius > maxRadius) {
            context.getSource().sendFailure(Component.text(
                    "Radius cannot exceed " + maxRadius + " blocks."));
            return 0;
        }
        int radius = requestedRadius != null ? requestedRadius : Math.min(nearConfig.defaultRadius(), maxRadius);
        double maxDistSq = (double) radius * (double) radius;

        Optional<SyrupPlayer> caller = context.getSource().player();
        SyrupLocation origin = context.getSource().location();
        boolean includeSpectators = caller.isEmpty() || caller.get().isSpectator();

        List<NearbyPlayer> nearby = new ArrayList<>();
        for (SyrupPlayer candidate : context.getSource().server().onlinePlayers()) {
            if (caller.isPresent() && candidate.uuid().equals(caller.get().uuid())) {
                continue;
            }
            if (!includeSpectators && candidate.isSpectator()) {
                continue;
            }
            SyrupLocation candidateLoc = candidate.location();
            if (!origin.dimension().equals(candidateLoc.dimension())) {
                continue;
            }
            double dx = candidateLoc.x() - origin.x();
            double dy = candidateLoc.y() - origin.y();
            double dz = candidateLoc.z() - origin.z();
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= maxDistSq) {
                nearby.add(new NearbyPlayer(plainText(candidate.displayName()), distSq));
            }
        }

        if (nearby.isEmpty()) {
            context.getSource().sendSuccess(
                    Component.text("No players found within " + radius + " blocks."), false);
            return 1;
        }

        nearby.sort(Comparator.comparingDouble(NearbyPlayer::distanceSq)
                .thenComparing(NearbyPlayer::displayName, String.CASE_INSENSITIVE_ORDER));
        String list = nearby.stream()
                .map(entry -> entry.displayName() + " (" + Math.round(Math.sqrt(entry.distanceSq())) + "m)")
                .collect(Collectors.joining(", "));
        String summary = "Nearby players within " + radius + " blocks (" + nearby.size() + "): " + list;
        context.getSource().sendSuccess(Component.text(summary), false);
        return nearby.size();
    }

    private static int kickMe(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = context.getSource().player();
        if (player.isEmpty()) {
            context.getSource().sendFailure(Component.text("Only a player can use this command."));
            return 0;
        }
        player.get().disconnect(Component.text("You disconnected yourself."));
        return 1;
    }

    private static int showLeaderboard(CommandContext<SyrupCommandSource> context, String statName) {
        Leaderboard leaderboard = LEADERBOARDS.stream()
                .filter(entry -> entry.name().equals(statName))
                .findFirst()
                .orElse(null);
        if (leaderboard == null) {
            context.getSource().sendFailure(Component.text(
                    "Unknown leaderboard '" + statName + "'. Available leaderboards: "
                            + String.join(", ", LEADERBOARD_NAMES)));
            return 0;
        }

        SyrupCommandSource source = context.getSource();
        SyrupServer server = source.server();
        Map<UUID, Double> values = leaderboard.values().apply(server);
        List<LeaderboardEntry> entries = new ArrayList<>();
        for (Map.Entry<UUID, Double> entry : values.entrySet()) {
            double value = entry.getValue();
            if (!Double.isFinite(value) || value == 0) {
                continue;
            }
            entries.add(new LeaderboardEntry(entry.getKey(), value));
        }

        entries.sort(Comparator.comparingDouble(LeaderboardEntry::value).reversed());
        if (entries.isEmpty()) {
            sendLeaderboardTitle(source, leaderboard);
            source.sendSuccess(Component.translatable()
                    .key("syrup_essentials.leaderboard.empty")
                    .fallback("No data.")
                    .color(NamedTextColor.GRAY)
                    .build(), false);
            return 0;
        }

        List<LeaderboardEntry> topEntries = List.copyOf(entries.subList(0, Math.min(20, entries.size())));
        UUID callerId = source.player().map(SyrupPlayer::uuid).orElse(null);

        List<UUID> unresolved = new ArrayList<>();
        for (LeaderboardEntry entry : topEntries) {
            if (resolveLocalPlayerName(server, entry.playerId()) == null
                    && PlayerNameLookup.shouldLookup(entry.playerId())) {
                unresolved.add(entry.playerId());
            }
        }

        if (unresolved.isEmpty()) {
            sendLeaderboardRows(source, server, leaderboard, callerId, topEntries);
        } else {
            PlayerNameLookup.resolveAllAsync(unresolved)
                    .whenComplete((ignored, error) -> server.execute(() ->
                            sendLeaderboardRows(source, server, leaderboard, callerId, topEntries)));
        }
        return entries.size();
    }

    private static void sendLeaderboardTitle(SyrupCommandSource source, Leaderboard leaderboard) {
        source.sendSuccess(Component.translatable()
                .key("syrup_essentials.leaderboard.title")
                .fallback("Leaderboard [ %s ]")
                .arguments(Component.text(leaderboard.name().replace('_', ' ')))
                .build(), false);
    }

    private static void sendLeaderboardRows(SyrupCommandSource source, SyrupServer server,
                                            Leaderboard leaderboard, UUID callerId,
                                            List<LeaderboardEntry> topEntries) {
        sendLeaderboardTitle(source, leaderboard);
        for (int i = 0; i < topEntries.size(); i++) {
            LeaderboardEntry entry = topEntries.get(i);
            int rank = i + 1;
            String name = resolvePlayerName(server, entry.playerId());
            String formattedValue = leaderboard.format().apply(entry.value());
            NamedTextColor rankColor = rank == 1 ? NamedTextColor.GOLD
                    : rank == 2 ? NamedTextColor.AQUA
                    : rank == 3 ? NamedTextColor.RED : NamedTextColor.GRAY;
            NamedTextColor nameColor = entry.playerId().equals(callerId)
                    ? NamedTextColor.GREEN : NamedTextColor.YELLOW;
            Component line = Component.text(String.format(Locale.ROOT, "#%02d ", rank), rankColor)
                    .append(Component.text(name, nameColor))
                    .append(Component.text(": " + formattedValue, NamedTextColor.WHITE));
            source.sendSuccess(line, false);
        }
    }

    private static String resolveLocalPlayerName(SyrupServer server, UUID playerId) {
        String name = server.player(playerId)
                .map(player -> plainText(player.displayName()))
                .orElseGet(() -> server.cachedPlayerName(playerId)
                        .or(() -> PlayerNameLookup.getCachedName(playerId))
                        .orElse(null));
        PlayerData saved = DataManager.getSavedPlayerData(server, playerId).orElse(null);
        if (saved != null && saved.getNickname() != null && !saved.getNickname().isBlank()) {
            name = plainText(formatNickname(saved.getNickname()));
        } else if (saved != null && saved.getPlayerName() != null && !saved.getPlayerName().isBlank()) {
            name = saved.getPlayerName();
        }
        return name;
    }

    private static String resolvePlayerName(SyrupServer server, UUID playerId) {
        String name = resolveLocalPlayerName(server, playerId);
        return name != null ? name : playerId.toString();
    }

    private static int listLeaderboards(CommandContext<SyrupCommandSource> context) {
        String options = String.join(", ", LEADERBOARD_NAMES);
        context.getSource().sendSuccess(Component.translatable()
                .key("syrup_essentials.leaderboard.options")
                .fallback("Available leaderboards: %s")
                .arguments(Component.text(options))
                .build(), false);
        return 1;
    }

    private static Leaderboard singleStat(String name, String customStatId,
                                          java.util.function.IntToDoubleFunction transform,
                                          DoubleFunction<String> format) {
        return new Leaderboard(name, server -> {
            Map<UUID, Integer> raw = server.readCustomStats(customStatId);
            Map<UUID, Double> result = new java.util.HashMap<>();
            for (Map.Entry<UUID, Integer> entry : raw.entrySet()) {
                double value = transform.applyAsDouble(entry.getValue());
                if (Double.isFinite(value) && value != 0) {
                    result.put(entry.getKey(), value);
                }
            }
            return result;
        }, format);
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

    private static String formatDistance(double centimeters) {
        double meters = centimeters / 100;
        double kilometers = meters / 1000;
        if (kilometers > 0.5) return DECIMAL_FORMAT.format(kilometers) + " km";
        return meters > 0.5 ? DECIMAL_FORMAT.format(meters) + " m" : DECIMAL_FORMAT.format(centimeters) + " cm";
    }

    private record Leaderboard(String name, Function<SyrupServer, Map<UUID, Double>> values,
                               DoubleFunction<String> format) {
    }

    private record LeaderboardEntry(UUID playerId, double value) {
    }
}
