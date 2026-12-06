package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.data.WorldData;
import net.syrupstudios.syrupessentials.util.CommandUtil;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.TeleportManager;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.command.SyrupSuggestions;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class TeleportCommands {
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");

    public static void register(SyrupCommandRegistrar registrar) {
        boolean registerToNamespace = SyrupEssentialsConfig.get().registerToNamespace();
        CommandUtil.setNamespaced(registerToNamespace);

        registrar.command("tpa", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                        .executes(TeleportCommands::tpa)));

        registrar.command("tpaccept", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("UUID", SyrupArguments.uuid())
                        .executes(TeleportCommands::tpaAcceptPlayerUUID))
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(TeleportCommands::tpaAcceptPlayer))
                        .executes(TeleportCommands::tpaAccept));

        registrar.command("tpdeny", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("UUID", SyrupArguments.uuid())
                        .executes(TeleportCommands::tpaDenyPlayerUUID))
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(TeleportCommands::tpaDenyPlayer))
                        .executes(TeleportCommands::tpaDeny));

        registrar.command("home", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestHomes)
                        .executes(TeleportCommands::namedHome))
                        .executes(TeleportCommands::home));

        registrar.command("listhomes", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.executes(TeleportCommands::listHomes));

        registrar.command("delhome", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestHomes)
                        .executes(TeleportCommands::delHome))
                        .executes(TeleportCommands::delDefaultHome));

        registrar.command("sethome", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                        .executes(TeleportCommands::setHome))
                        .executes(TeleportCommands::setDefaultHome));

        registrar.command("homefor", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> homeFor(context, StringArgumentType.getString(context, "player"), null))
                        .then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                                .suggests(TeleportCommands::suggestHomesFor)
                                .executes(context -> homeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("sethomefor", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> setHomeFor(context, StringArgumentType.getString(context, "player"), "home"))
                        .then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                                .executes(context -> setHomeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("delhomefor", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> delHomeFor(context, StringArgumentType.getString(context, "player"), null))
                        .then(SyrupCommandBuilders.argument("home_name", StringArgumentType.string())
                                .suggests(TeleportCommands::suggestHomesFor)
                                .executes(context -> delHomeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("listhomesfor", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> listHomesFor(context, StringArgumentType.getString(context, "player")))));

        registrar.command("warp", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("warp_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestWarps)
                        .executes(TeleportCommands::warp)));

        registrar.command("setwarp", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("warp_name", StringArgumentType.string())
                        .executes(TeleportCommands::setWarp)));

        registrar.command("delwarp", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("warp_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestWarps)
                        .executes(TeleportCommands::delWarp)));

        registrar.command("listwarps", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.executes(TeleportCommands::listWarps));

        registrar.command("back", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().back().enabled(),
                command -> command.executes(TeleportCommands::back));

        registrar.command("spawn", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().spawn().enabled(),
                command -> command.executes(TeleportCommands::spawn));

        registrar.command("tpahere", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                        .executes(TeleportCommands::tpahere)));

        registrar.command("teleport_last", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().teleportLast().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(TeleportCommands::teleportLast)));

        registrar.command("tpx", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().tpx().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("dimension", SyrupArguments.dimension())
                        .executes(TeleportCommands::tpx)));

        registrar.command("jump", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().jump().enabled(),
                command -> command.executes(TeleportCommands::jump));

        registrar.command("rtp", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().rtp().enabled(),
                command -> command.executes(TeleportCommands::rtp));
    }

    private static SyrupPlayer requirePlayer(SyrupCommandSource source) {
        return source.player().orElseThrow(() -> new IllegalStateException("Only a player can use this command."));
    }

    /** Sends feedback to the source. */
    private static void success(SyrupCommandSource source, String message) {
        source.sendSuccess(Component.text(message), false);
    }

    /** Sends a failure to a player as a plain system message. Other sources get a failure message. */
    private static void failure(SyrupCommandSource source, String message) {
        Optional<SyrupPlayer> player = source.player();
        if (player.isPresent()) {
            player.get().sendMessage(Component.text(message));
        } else {
            source.sendFailure(Component.text(message));
        }
    }

    private static int runPlayerTeleport(
            SyrupCommandSource source,
            SyrupPlayer player,
            TeleportManager.TeleportType type,
            SyrupLocation initialTarget,
            Supplier<Optional<SyrupLocation>> targetSupplier,
            boolean addToHistory,
            Consumer<SyrupLocation> onSuccess
    ) {
        Optional<String> blocked = TeleportManager.checkOriginAndDestination(
                player, type, initialTarget.dimension());
        if (blocked.isPresent()) {
            source.sendFailure(Component.text(blocked.get()));
            return 0;
        }
        return TeleportManager.scheduleTeleport(
                player, type, targetSupplier, addToHistory, onSuccess
        ) ? 1 : 0;
    }

    private static int spawn(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            SyrupLocation spawnTarget = source.server().spawnLocation();
            return runPlayerTeleport(
                    source,
                    player,
                    TeleportManager.TeleportType.SPAWN,
                    spawnTarget,
                    () -> Optional.of(spawnTarget),
                    true,
                    dest -> { }
            );
        } catch (Exception e) {
            LOGGER.error("Error teleporting player to spawn", e);
        }
        return 0;
    }

    private static int rtp(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            String dimension = player.location().dimension();
            if (!TeleportManager.isRtpAllowed(dimension)) {
                source.sendFailure(Component.text("Random teleportation is not allowed in " + dimension + "."));
                return 0;
            }
            if (TeleportManager.hasPendingWarmup(player.uuid())) {
                source.sendFailure(Component.text("You already have a teleport in progress."));
                return 0;
            }
            long remaining = TeleportManager.getRemainingCooldownSeconds(
                    player.uuid(), TeleportManager.TeleportType.RTP);
            if (remaining > 0) {
                source.sendFailure(Component.text("You must wait " + remaining + "s before using /rtp again."));
                return 0;
            }
            Optional<SyrupLocation> target = TeleportManager.findRandomSafeLocation(player);
            if (target.isEmpty()) {
                source.sendFailure(Component.text("Could not find a safe random teleport location. Please try again."));
                return 0;
            }
            SyrupLocation found = target.get();
            return TeleportManager.scheduleTeleport(
                    player,
                    TeleportManager.TeleportType.RTP,
                    () -> Optional.of(found),
                    true,
                    dest -> player.sendMessage(Component.text(String.format(
                            Locale.ROOT,
                            "Teleported to %d, %d, %d.",
                            (int) Math.floor(dest.x()),
                            (int) Math.floor(dest.y()),
                            (int) Math.floor(dest.z()))))
            ) ? 1 : 0;
        } catch (Exception e) {
            LOGGER.error("Error running /rtp", e);
            source.sendFailure(Component.text("Unable to find a random teleport location."));
            return 0;
        }
    }

    private static int tpx(CommandContext<SyrupCommandSource> context) {
        try {
            SyrupPlayer player = requirePlayer(context.getSource());
            String dimension = SyrupArguments.getDimension(context, "dimension");
            SyrupLocation loc = player.location();
            return TeleportManager.teleportPlayer(
                    new SyrupLocation(dimension, loc.x(), loc.y(), loc.z(), 0.0f, 0.0f),
                    player,
                    true
            ) ? 1 : 0;
        } catch (Exception e) {
            LOGGER.error("Error teleporting player to other dimension", e);
            return 0;
        }
    }

    private static int jump(CommandContext<SyrupCommandSource> context) {
        try {
            return TeleportManager.jump(context.getSource());
        } catch (Exception e) {
            LOGGER.error("Error jumping to position", e);
            return 0;
        }
    }

    private static int teleportLast(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            Optional<SyrupPlayer> maybeCaller = source.player();
            if (maybeCaller.isEmpty()) {
                source.sendFailure(Component.text("Only a player can use this command."));
                return 0;
            }
            SyrupPlayer caller = maybeCaller.get();
            SyrupServer server = source.server();
            String playerInput = StringArgumentType.getString(context, "player");
            Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
            if (resolved.isEmpty()) {
                source.sendFailure(Component.text("Player '" + playerInput + "' was not found."));
                return 0;
            }
            HomeTargetPlayer target = resolved.get();
            Optional<SyrupPlayer> onlineTarget = server.player(target.id());
            Optional<SyrupLocation> destination = Optional.empty();
            if (onlineTarget.isPresent()) {
                PlayerData onlineData = DataManager.getOrCreatePlayer(onlineTarget.get()).orElse(null);
                if (onlineData != null) {
                    int maxHistory = SyrupEssentialsConfig.get().teleportation().back().maxHistory();
                    destination = onlineData.peekLocationHistory(maxHistory)
                            .or(() -> Optional.ofNullable(onlineData.getLastLocation()));
                }
            } else {
                destination = DataManager.getSavedPlayerData(server, target.id())
                        .map(PlayerData::getLastLocation);
            }

            if (destination.isPresent()) {
                TeleportManager.teleportPlayer(destination.get(), caller, true);
                source.sendSuccess(Component.text("Teleporting to last location of " + target.name() + "."), false);
                return 1;
            }
            source.sendFailure(Component.text("No previous location found for " + target.name() + "."));
        } catch (Exception e) {
            LOGGER.error("Error teleporting admin to other player's last location", e);
        }
        return 0;
    }

    private static CompletableFuture<Suggestions> suggestHomes(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder suggestionsBuilder
    ) {
        try {
            SyrupPlayer player = requirePlayer(context.getSource());
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            data.getHomes().getDestinations().forEach((key, value) -> suggestionsBuilder.suggest(key));
        } catch (Exception e) {
            LOGGER.error("Error gathering home suggestion", e);
        }
        return suggestionsBuilder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestWarps(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder suggestionsBuilder
    ) {
        try {
            WorldData worldData = DataManager.getOrCreateWorld(context.getSource().server()).orElseThrow();
            worldData.getWarps().getDestinations().forEach((key, value) -> suggestionsBuilder.suggest(key));
        } catch (Exception e) {
            LOGGER.error("Error gathering warp suggestion", e);
        }
        return suggestionsBuilder.buildFuture();
    }

    private static int back(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            int maxHistory = SyrupEssentialsConfig.get().teleportation().back().maxHistory();
            Optional<SyrupLocation> lastLocation = data.peekLocationHistory(maxHistory);

            if (lastLocation.isPresent()) {
                return runPlayerTeleport(
                        source,
                        player,
                        TeleportManager.TeleportType.BACK,
                        lastLocation.get(),
                        () -> data.peekLocationHistory(maxHistory),
                        false,
                        dest -> {
                            data.popLocationHistory(maxHistory);
                            player.sendMessage(Component.text("Returned to last location"));
                        }
                );
            } else {
                failure(source, "No Previous location to teleport to..");
            }
        } catch (Exception e) {
            LOGGER.error("Error teleporting player to last location", e);
        }
        return 0;
    }

    private static int delWarp(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupServer server = source.server();
            String warpName = context.getArgument("warp_name", String.class);
            WorldData worldData = DataManager.getOrCreateWorld(server).orElseThrow();

            if (worldData.getWarps().getDestinations().containsKey(warpName)) {
                worldData.deleteWarp(warpName);
                if (worldData.getWarps().getDestinations().containsKey(warpName)) {
                    failure(source, "Unable to Delete Warp");
                    return 0;
                }
                success(source, String.format("Successfully Removed Warp: %s", warpName));
                return 1;
            }
        } catch (Exception e) {
            failure(source, "Unable to Delete Warp");
            return 0;
        }
        return 1;
    }

    private static int setWarp(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupServer server = source.server();
            String warpName = context.getArgument("warp_name", String.class);
            WorldData worldData = DataManager.getOrCreateWorld(server).orElseThrow();
            worldData.createWarp(warpName, requirePlayer(source).location());
            success(source, String.format("Successfully Created Warp: %s", warpName));
        } catch (Exception e) {
            failure(source, "Unable to Create Warp");
            return 0;
        }
        return 1;
    }

    private static int warp(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            String warpName = context.getArgument("warp_name", String.class);

            WorldData worldData = DataManager.getOrCreateWorld(source.server()).orElseThrow();
            SyrupLocation warpTarget = worldData.getWarps().getDestinations().get(warpName);
            if (warpTarget != null) {
                return runPlayerTeleport(
                        source,
                        player,
                        TeleportManager.TeleportType.WARP,
                        warpTarget,
                        () -> Optional.ofNullable(worldData.getWarps().getDestinations().get(warpName)),
                        true,
                        dest -> player.sendMessage(Component.text(
                                String.format("Warping to: %s", warpName)))
                );
            } else {
                failure(source, String.format("No Warps Found Named: %s", warpName));
                return 0;
            }
        } catch (Exception e) {
            failure(source, "Error Occurred While Warping");
            return 0;
        }
    }

    private static int listWarps(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            DataManager.getOrCreateWorld(source.server()).orElseThrow()
                    .getWarps()
                    .getDestinations()
                    .keySet()
                    .forEach(w -> player.sendMessage(Component.text(w)));
        } catch (Exception e) {
            failure(source, "Error Occurred While Listing Warps");
            return 0;
        }
        return 1;
    }

    private static int setDefaultHome(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            if (!canSetHome(source, player, data, "home")) {
                return 0;
            }
            data.addHome("home", player.location());
            success(source, "Successfully set home");
            return 1;
        } catch (Exception e) {
            failure(source, "Unable to Set Home");
            return 0;
        }
    }

    private static int setHome(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            String homeName = context.getArgument("home_name", String.class);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            if (!canSetHome(source, player, data, homeName)) {
                return 0;
            }
            data.addHome(homeName, player.location());
            success(source, String.format("Successfully added home: %s", homeName));
        } catch (Exception e) {
            failure(source, "Unable to Set Home");
            LOGGER.error("Error occurred while trying to set home: {}", e.toString());
        }
        return 1;
    }

    private static boolean canSetHome(
            SyrupCommandSource source,
            SyrupPlayer player,
            PlayerData data,
            String homeName
    ) {
        String dimension = player.location().dimension();
        if (TeleportManager.isSetHomeBlocked(dimension)) {
            source.sendFailure(Component.text("You cannot set homes in " + dimension + "."));
            return false;
        }
        int maximumHomes = SyrupEssentialsConfig.get().teleportation().home().maxHomes();
        String normalizedName = homeName.toLowerCase(Locale.ROOT);
        boolean replacingExistingHome = data.getHomes().getDestinations().containsKey(normalizedName);

        if (!replacingExistingHome && maximumHomes >= 0
                && data.getHomes().getDestinations().size() >= maximumHomes) {
            failure(source, "You have reached the maximum of " + maximumHomes + " homes.");
            return false;
        }
        return true;
    }

    private static int listHomes(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            success(source, DataManager.getOrCreatePlayer(requirePlayer(source))
                    .orElseThrow()
                    .getHomes()
                    .listNames());
        } catch (Exception e) {
            failure(source, "Unable To List Homes");
        }
        return 1;
    }

    private static int delDefaultHome(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            Map<String, SyrupLocation> homes = data.getHomes().getDestinations();

            if (homes.size() == 1) {
                homes.clear();
                data.triggerUpdate();
                success(source, "Successfully removed home.");
                return 1;
            }
            failure(source, "Please specify which home to delete. /delhome (name of home here)");
        } catch (Exception e) {
            failure(source, "Unable to delete home");
            LOGGER.error("Error deleting default home: {}", e.toString());
        }
        return 0;
    }

    private static int delHome(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            Map<String, SyrupLocation> homes = data.getHomes().getDestinations();
            String homeName = context.getArgument("home_name", String.class);
            if (!homes.containsKey(homeName)) {
                failure(source, "No home saved with name: " + homeName);
                return 0;
            }
            data.removeHome(homeName);

            if (data.getHomes().getDestinations().containsKey(homeName)) {
                failure(source, "Unable to delete home");
                return 0;
            }
            success(source, "Successfully removed home with name: " + homeName);
            data.triggerUpdate();
            return 1;
        } catch (Exception e) {
            failure(source, "Unable to delete home");
            LOGGER.error("Error occurred while deleting a player home: ", e);
        }
        return 0;
    }

    private static Optional<SyrupLocation> resolveDefaultHomeTarget(PlayerData player) {
        Map<String, SyrupLocation> homes = player.getHomes().getDestinations();
        if (homes.size() == 1) {
            return Optional.of(homes.get(homes.keySet().iterator().next()));
        }
        return Optional.ofNullable(homes.get("home"));
    }

    private record HomeTargetPlayer(UUID id, String name) {
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNames(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = context.getSource().server().onlinePlayers().stream()
                .map(SyrupPlayer::name)
                .toList();
        return SyrupSuggestions.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestHomesFor(
            CommandContext<SyrupCommandSource> context,
            SuggestionsBuilder builder
    ) {
        try {
            String playerInput = StringArgumentType.getString(context, "player");
            SyrupServer server = context.getSource().server();
            Optional<HomeTargetPlayer> target = resolveHomeTarget(server, playerInput);
            if (target.isEmpty()) {
                return builder.buildFuture();
            }
            Optional<PlayerData> data = DataManager.getSavedPlayerData(server, target.get().id());
            if (data.isEmpty()) {
                return builder.buildFuture();
            }
            return SyrupSuggestions.suggest(data.get().getHomes().getDestinations().keySet(), builder);
        } catch (Exception ignored) {
            return builder.buildFuture();
        }
    }

    private static Optional<HomeTargetPlayer> resolveHomeTarget(SyrupServer server, String input) {
        for (SyrupPlayer online : server.onlinePlayers()) {
            String name = online.name();
            if (name.equalsIgnoreCase(input)) {
                return Optional.of(new HomeTargetPlayer(online.uuid(), name));
            }
        }
        try {
            UUID parsedId = UUID.fromString(input);
            Optional<SyrupPlayer> online = server.player(parsedId);
            if (online.isPresent()) {
                return Optional.of(new HomeTargetPlayer(parsedId, online.get().name()));
            }
            Optional<PlayerData> saved = DataManager.getSavedPlayerData(server, parsedId);
            if (saved.isPresent()) {
                return Optional.of(new HomeTargetPlayer(parsedId, saved.get().getPlayerName()));
            }
            if (server.hasPlayerData(parsedId)) {
                return Optional.of(new HomeTargetPlayer(parsedId, parsedId.toString()));
            }
            return Optional.empty();
        } catch (IllegalArgumentException ignored) {
        }

        Optional<HomeTargetPlayer> cached = findCachedHomeProfile(server, input);
        if (cached.isPresent()) {
            HomeTargetPlayer found = cached.get();
            if (DataManager.getSavedPlayerData(server, found.id()).isPresent()
                    || server.hasPlayerData(found.id())) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    /** Looks up a cached player profile by name. */
    private static Optional<HomeTargetPlayer> findCachedHomeProfile(SyrupServer server, String input) {
        return server.cachedProfile(input).map(profile -> new HomeTargetPlayer(profile.uuid(), profile.name()));
    }

    private static int homeFor(CommandContext<SyrupCommandSource> context, String playerInput, String requestedName) {
        SyrupCommandSource source = context.getSource();
        SyrupPlayer caller = source.player().orElse(null);
        if (caller == null) {
            source.sendFailure(Component.text("Only a player can use this command."));
            return 0;
        }
        SyrupServer server = source.server();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            source.sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            source.sendFailure(Component.text(target.name() + " has no homes set."));
            return 0;
        }

        Map<String, SyrupLocation> homes = dataOpt.get().getHomes().getDestinations();
        String resolvedName;
        SyrupLocation destination;
        if (requestedName != null) {
            resolvedName = requestedName;
            destination = homes.get(requestedName);
            if (destination == null) {
                source.sendFailure(Component.text(
                        target.name() + " has no home named '" + requestedName + "'."));
                return 0;
            }
        } else if (homes.size() == 1) {
            resolvedName = homes.keySet().iterator().next();
            destination = homes.get(resolvedName);
        } else {
            resolvedName = "home";
            destination = homes.get("home");
            if (destination == null) {
                source.sendFailure(Component.text(
                        target.name() + " has no default home set. Specify a home name."));
                return 0;
            }
        }

        TeleportManager.teleportPlayer(destination, caller, true);
        source.sendSuccess(
                Component.text("Teleported to " + target.name() + "'s home '" + resolvedName + "'."), false);
        return 1;
    }

    private static int setHomeFor(CommandContext<SyrupCommandSource> context, String playerInput, String homeName) {
        SyrupCommandSource source = context.getSource();
        SyrupPlayer caller = source.player().orElse(null);
        if (caller == null) {
            source.sendFailure(Component.text("Only a player can use this command."));
            return 0;
        }
        SyrupServer server = source.server();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            source.sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        PlayerData data = DataManager.getSavedPlayerData(server, target.id())
                .orElseGet(() -> new PlayerData(target.id(), target.name()));
        data.addHome(homeName, caller.location());
        if (!DataManager.savePlayerData(data)) {
            source.sendFailure(Component.text("Could not save home for " + target.name() + "."));
            return 0;
        }
        source.sendSuccess(
                Component.text("Set home '" + homeName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int delHomeFor(CommandContext<SyrupCommandSource> context, String playerInput, String requestedName) {
        SyrupCommandSource source = context.getSource();
        SyrupServer server = source.server();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            source.sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            source.sendFailure(Component.text(target.name() + " has no homes set."));
            return 0;
        }
        PlayerData data = dataOpt.get();
        Map<String, SyrupLocation> homes = data.getHomes().getDestinations();

        String removedName;
        if (requestedName != null) {
            if (!homes.containsKey(requestedName)) {
                source.sendFailure(Component.text(
                        target.name() + " has no home named '" + requestedName + "'."));
                return 0;
            }
            removedName = requestedName;
        } else if (homes.size() == 1) {
            removedName = homes.keySet().iterator().next();
        } else {
            source.sendFailure(Component.text(
                    "Please specify which home to delete: /delhomefor " + target.name() + " <home_name>"));
            return 0;
        }

        data.removeHome(removedName);
        if (!DataManager.savePlayerData(data)) {
            source.sendFailure(Component.text("Could not save home deletion for " + target.name() + "."));
            return 0;
        }
        source.sendSuccess(
                Component.text("Deleted home '" + removedName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int listHomesFor(CommandContext<SyrupCommandSource> context, String playerInput) {
        SyrupCommandSource source = context.getSource();
        SyrupServer server = source.server();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            source.sendFailure(Component.text("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            source.sendSuccess(Component.text(target.name() + " has no homes set."), false);
            return 1;
        }
        List<String> names = new ArrayList<>(dataOpt.get().getHomes().getDestinations().keySet());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        source.sendSuccess(
                Component.text("Homes for " + target.name() + " (" + names.size() + "): " + String.join(", ", names)),
                false);
        return names.size();
    }

    private static int home(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            Optional<SyrupLocation> homeTarget = resolveDefaultHomeTarget(data);
            if (homeTarget.isPresent()) {
                return runPlayerTeleport(
                        source,
                        player,
                        TeleportManager.TeleportType.HOME,
                        homeTarget.get(),
                        () -> resolveDefaultHomeTarget(data),
                        true,
                        dest -> { }
                );
            } else {
                failure(source, "No default home set.");
            }
        } catch (Exception e) {
            failure(source, "Unable To Teleport player to desired home.");
        }
        return 0;
    }

    private static int namedHome(CommandContext<SyrupCommandSource> context) {
        SyrupCommandSource source = context.getSource();
        try {
            SyrupPlayer player = requirePlayer(source);
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            String homeName = context.getArgument("home_name", String.class);
            SyrupLocation homeTarget = data.getHomes().getDestinations().get(homeName);
            if (homeTarget != null) {
                return runPlayerTeleport(
                        source,
                        player,
                        TeleportManager.TeleportType.HOME,
                        homeTarget,
                        () -> Optional.ofNullable(data.getHomes().getDestinations().get(homeName)),
                        true,
                        dest -> { }
                );
            } else {
                failure(source, String.format("No home with name: %s", homeName));
            }
        } catch (Exception e) {
            failure(source, "Unable To Teleport player to desired home.");
        }
        return 0;
    }

    private static int tpaDeny(CommandContext<SyrupCommandSource> context) {
        try {
            return TeleportManager.denyTeleportRequest(requirePlayer(context.getSource()));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaDenyPlayer(CommandContext<SyrupCommandSource> context) {
        try {
            return TeleportManager.denyTeleportRequestPlayer(
                    requirePlayer(context.getSource()),
                    SyrupArguments.getPlayer(context, "player"));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAccept(CommandContext<SyrupCommandSource> context) {
        try {
            return TeleportManager.approveTeleportRequest(requirePlayer(context.getSource()));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAcceptPlayer(CommandContext<SyrupCommandSource> context) {
        try {
            return TeleportManager.approveTeleportRequestPlayer(
                    requirePlayer(context.getSource()),
                    SyrupArguments.getPlayer(context, "player"));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAcceptPlayerUUID(CommandContext<SyrupCommandSource> context) {
        try {
            SyrupCommandSource source = context.getSource();
            return TeleportManager.approveTeleportRequestPlayer(
                    requirePlayer(source),
                    source.server().player(SyrupArguments.getUuid(context, "UUID")).orElse(null));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaDenyPlayerUUID(CommandContext<SyrupCommandSource> context) {
        try {
            SyrupCommandSource source = context.getSource();
            return TeleportManager.denyTeleportRequestPlayer(
                    requirePlayer(source),
                    source.server().player(SyrupArguments.getUuid(context, "UUID")).orElse(null));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpa(CommandContext<SyrupCommandSource> context) {
        return sendTpaRequest(context, false);
    }

    private static int tpahere(CommandContext<SyrupCommandSource> context) {
        return sendTpaRequest(context, true);
    }

    private static int sendTpaRequest(CommandContext<SyrupCommandSource> context, boolean tpaHere) {
        SyrupCommandSource source = context.getSource();
        String actionName = tpaHere ? "Teleport-Here" : "TPA";
        try {
            SyrupPlayer sender = requirePlayer(source);
            SyrupPlayer target = SyrupArguments.getPlayer(context, "player");
            int result = tpaHere
                    ? TeleportManager.tpaHereRequest(source, sender, target.name())
                    : TeleportManager.tpaRequest(source, sender, target.name());
            if (result == 1) {
                success(source, "Sending " + actionName + " Request..");
            }
            return result;
        } catch (Exception e) {
            failure(source, "Unable To Process " + actionName + " Request.");
            LOGGER.error("Error processing {} Request.", actionName, e);
            return 0;
        }
    }
}
