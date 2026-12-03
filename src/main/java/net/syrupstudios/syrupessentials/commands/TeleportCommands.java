package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.logging.LogUtils;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.syrupstudios.syruplibrary.teleport.TeleportTarget;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.data.WorldData;
import net.syrupstudios.syrupessentials.util.CommandUtil;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.TeleportManager;
import org.slf4j.Logger;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static net.syrupstudios.syrupessentials.util.TeleportManager.teleportPlayer;

public class TeleportCommands {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static void register(SyrupCommands.Registrar registrar) {
        boolean registerToNamespace = SyrupEssentialsConfig.get().registerToNamespace();
        CommandUtil.setNamespaced(registerToNamespace);

        registrar.command("tpa", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(Commands.argument("player", EntityArgument.player())
                        .executes(TeleportCommands::tpa)));

        registrar.command("tpaccept", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(Commands.argument("UUID", UuidArgument.uuid())
                        .executes(TeleportCommands::tpaAcceptPlayerUUID))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(TeleportCommands::tpaAcceptPlayer))
                        .executes(TeleportCommands::tpaAccept));

        registrar.command("tpdeny", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(Commands.argument("UUID", UuidArgument.uuid())
                        .executes(TeleportCommands::tpaDenyPlayerUUID))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(TeleportCommands::tpaDenyPlayer))
                        .executes(TeleportCommands::tpaDeny));

        registrar.command("home", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("home_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestHomes)
                        .executes(TeleportCommands::namedHome))
                        .executes(TeleportCommands::home));

        registrar.command("listhomes", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.executes(TeleportCommands::listHomes));

        registrar.command("delhome", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("home_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestHomes)
                        .executes(TeleportCommands::delHome))
                        .executes(TeleportCommands::delDefaultHome));

        registrar.command("sethome", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("home_name", StringArgumentType.string())
                        .executes(TeleportCommands::setHome))
                        .executes(TeleportCommands::setDefaultHome));

        registrar.command("homefor", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> homeFor(context, StringArgumentType.getString(context, "player"), null))
                        .then(Commands.argument("home_name", StringArgumentType.string())
                                .suggests(TeleportCommands::suggestHomesFor)
                                .executes(context -> homeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("sethomefor", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> setHomeFor(context, StringArgumentType.getString(context, "player"), "home"))
                        .then(Commands.argument("home_name", StringArgumentType.string())
                                .executes(context -> setHomeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("delhomefor", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> delHomeFor(context, StringArgumentType.getString(context, "player"), null))
                        .then(Commands.argument("home_name", StringArgumentType.string())
                                .suggests(TeleportCommands::suggestHomesFor)
                                .executes(context -> delHomeFor(
                                        context,
                                        StringArgumentType.getString(context, "player"),
                                        StringArgumentType.getString(context, "home_name"))))));

        registrar.command("listhomesfor", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().home().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(context -> listHomesFor(context, StringArgumentType.getString(context, "player")))));

        registrar.command("warp", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(Commands.argument("warp_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestWarps)
                        .executes(TeleportCommands::warp)));

        registrar.command("setwarp", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(Commands.argument("warp_name", StringArgumentType.string())
                        .executes(TeleportCommands::setWarp)));

        registrar.command("teleport_last", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().teleportLast().enabled(),
                command -> command.then(Commands.argument("player", StringArgumentType.word())
                        .suggests(TeleportCommands::suggestOnlinePlayerNames)
                        .executes(TeleportCommands::teleportLast)));

        registrar.command("delwarp", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.then(Commands.argument("warp_name", StringArgumentType.string())
                        .suggests(TeleportCommands::suggestWarps)
                        .executes(TeleportCommands::delWarp)));

        registrar.command("tpx", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().tpx().enabled(),
                command -> command.then(Commands.argument("dimension", DimensionArgument.dimension())
                        .executes(TeleportCommands::tpx)));

        registrar.command("listwarps", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().warp().enabled(),
                command -> command.executes(TeleportCommands::listWarps));

        registrar.command("back", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().back().enabled(),
                command -> command.executes(TeleportCommands::back));

        registrar.command("spawn", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().spawn().enabled(),
                command -> command.executes(TeleportCommands::spawn));

        registrar.command("tpahere", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().tpa().enabled(),
                command -> command.then(Commands.argument("player", EntityArgument.player())
                        .executes(TeleportCommands::tpahere)));

        registrar.command("jump", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().jump().enabled(),
                command -> command.executes(TeleportCommands::jump));

        registrar.command("rtp", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().teleportation().rtp().enabled(),
                command -> command.executes(TeleportCommands::rtp));
    }

    private static int runPlayerTeleport(
            CommandContext<CommandSourceStack> context,
            TeleportManager.TeleportType type,
            TeleportTarget initialTarget,
            Supplier<Optional<TeleportTarget>> targetSupplier,
            boolean addToHistory,
            Consumer<TeleportTarget> onSuccess
    ) throws CommandSyntaxException {
        ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
        Optional<String> blocked = TeleportManager.checkOriginAndDestination(
                serverPlayer, type, initialTarget.dimension());
        if (blocked.isPresent()) {
            context.getSource().sendFailure(Component.literal(blocked.get()));
            return 0;
        }
        return TeleportManager.scheduleTeleport(
                context.getSource(), serverPlayer, type, targetSupplier, addToHistory, onSuccess
        ) ? 1 : 0;
    }

    private static int rtp(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            ServerLevel level = (ServerLevel) serverPlayer.level();
            if (!TeleportManager.isRtpAllowed(level.dimension())) {
                context.getSource().sendFailure(Component.literal(
                        "Random teleportation is not allowed in " + TeleportManager.dimensionId(level.dimension()) + "."));
                return 0;
            }
            if (TeleportManager.hasPendingWarmup(serverPlayer.getUUID())) {
                context.getSource().sendFailure(Component.literal("You already have a teleport in progress."));
                return 0;
            }
            long remaining = TeleportManager.getRemainingCooldownSeconds(
                    serverPlayer.getUUID(), TeleportManager.TeleportType.RTP);
            if (remaining > 0) {
                context.getSource().sendFailure(Component.literal(
                        "You must wait " + remaining + "s before using /rtp again."));
                return 0;
            }
            Optional<TeleportTarget> target = TeleportManager.findRandomSafeLocation(level, serverPlayer);
            if (target.isEmpty()) {
                context.getSource().sendFailure(Component.literal(
                        "Could not find a safe random teleport location. Please try again."));
                return 0;
            }
            TeleportTarget found = target.get();
            return TeleportManager.scheduleTeleport(
                    context.getSource(),
                    serverPlayer,
                    TeleportManager.TeleportType.RTP,
                    () -> Optional.of(found),
                    true,
                    dest -> serverPlayer.sendSystemMessage(Component.literal(String.format(
                            Locale.ROOT,
                            "Teleported to %d, %d, %d.",
                            (int) Math.floor(dest.position().x),
                            (int) Math.floor(dest.position().y),
                            (int) Math.floor(dest.position().z))))
            ) ? 1 : 0;
        } catch (Exception e) {
            LOGGER.error("Error running /rtp", e);
            context.getSource().sendFailure(Component.literal("Unable to find a random teleport location."));
            return 0;
        }
    }

    private static int tpx(CommandContext<CommandSourceStack> context) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            teleportPlayer(
                    new TeleportTarget(DimensionArgument.getDimension(context, "dimension").dimension(), serverPlayer.position(), 0.0f, 0.0f),
                    serverPlayer,
                    true
            );
        } catch (Exception e) {
            LOGGER.error("Error teleporting player to other dimension", e);
        }
        return 0;
    }

    public static int jump(CommandContext<CommandSourceStack> context) {
        try{
            return TeleportManager.jump(context);
        } catch (Exception e) {
            LOGGER.error("Error jumping to position", e);
        }
        return 0;
    }

    private static int teleportLast(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer caller = context.getSource().getPlayer();
            if (caller == null) {
                context.getSource().sendFailure(Component.literal("Only a player can use this command."));
                return 0;
            }
            MinecraftServer server = context.getSource().getServer();
            String playerInput = StringArgumentType.getString(context, "player");
            Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
            if (resolved.isEmpty()) {
                context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
                return 0;
            }
            HomeTargetPlayer target = resolved.get();
            ServerPlayer onlineTarget = server.getPlayerList().getPlayer(target.id());
            Optional<TeleportTarget> destination = Optional.empty();
            if (onlineTarget != null) {
                PlayerData onlineData = DataManager.getOrCreatePlayer(onlineTarget).orElse(null);
                if (onlineData != null) {
                    destination = onlineData.peekLocationHistory()
                            .or(() -> Optional.ofNullable(onlineData.getLastLocation()));
                }
            } else {
                destination = DataManager.getSavedPlayerData(server, target.id())
                        .map(PlayerData::getLastLocation);
            }

            if (destination.isPresent()) {
                teleportPlayer(destination.get(), caller, true);
                context.getSource().sendSuccess(
                        () -> Component.literal("Teleporting to last location of " + target.name() + "."), false);
                return 1;
            }
            context.getSource().sendFailure(
                    Component.literal("No previous location found for " + target.name() + "."));
        } catch (Exception e) {
            LOGGER.error("Error teleporting admin to other player's last location", e);
        }
        return 0;
    }

    private static int spawn(CommandContext<CommandSourceStack> context) {
        try {
            ServerLevel level = context.getSource().getServer().overworld();
            BlockPos spawnPos = TeleportManager.getWorldSpawnPos(level);
            TeleportTarget spawnTarget = new TeleportTarget(
                    level.dimension(), Vec3.atCenterOf(spawnPos), 0.0f, 0.0f);
            return runPlayerTeleport(
                    context,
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

    private static CompletableFuture<Suggestions> suggestHomes(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder suggestionsBuilder
    ) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            player.getHomes().getDestinations().forEach((key, value) -> suggestionsBuilder.suggest(key));
        } catch (Exception e) {
            LOGGER.error("Error gathering home suggestion",e);
        }
        return suggestionsBuilder.buildFuture();
    }

    private static CompletableFuture<Suggestions> suggestWarps(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder suggestionsBuilder
    ) {
        try{
            WorldData worldData = DataManager.getOrCreateWorld(context.getSource().getServer()).orElseThrow();
            worldData.getWarps().getDestinations().forEach((key, value) -> suggestionsBuilder.suggest(key));
        } catch (Exception e) {
            LOGGER.error("Error gathering warp suggestion",e);
        }
        return suggestionsBuilder.buildFuture();
    }

    private static int back(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            Optional<TeleportTarget> lastLocation = player.peekLocationHistory();

            if (lastLocation.isPresent()) {
                return runPlayerTeleport(
                        context,
                        TeleportManager.TeleportType.BACK,
                        lastLocation.get(),
                        player::peekLocationHistory,
                        false,
                        dest -> {
                            player.popLocationHistory();
                            serverPlayer.sendSystemMessage(Component.literal("Returned to last location"));
                        }
                );
            } else {
                CommandUtil.commandFailure("No Previous location to teleport to..", context);
            }
        } catch (Exception e) {
            LOGGER.error("Error teleporting player to last location", e);
        }
        return 0;
    }

    private static int delWarp(CommandContext<CommandSourceStack> context) {
        try {
            MinecraftServer server = context.getSource().getServer();
            String warpName = context.getArgument("warp_name", String.class);
            WorldData worldData = DataManager.getOrCreateWorld(server).orElseThrow();

            if(worldData.getWarps().getDestinations().containsKey(warpName)){
                worldData.deleteWarp(warpName);
                if(worldData.getWarps().getDestinations().containsKey(warpName)){
                    CommandUtil.commandFailure("Unable to Delete Warp", context);
                    return 0;
                }
                CommandUtil.commandSuccess(
                        String.format("Successfully Removed Warp: %s", warpName), context);
                return 1;
            }
        } catch (Exception e){
            CommandUtil.commandFailure("Unable to Delete Warp", context);
            return 0;
        }
        return 1;
    }

    private static int setWarp(CommandContext<CommandSourceStack> context) {
        try {
            MinecraftServer server = context.getSource().getServer();
            String warpName = context.getArgument("warp_name", String.class);
            WorldData worldData = DataManager.getOrCreateWorld(server).orElseThrow();
            worldData.createWarp(warpName, Objects.requireNonNull(context.getSource().getPlayer()));
            CommandUtil.commandSuccess(
                    String.format("Successfully Created Warp: %s", warpName), context);
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable to Create Warp", context);
            return 0;
        }
        return 1;
    }

    private static int warp(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            String warpName = context.getArgument("warp_name", String.class);

            WorldData worldData = DataManager.getOrCreateWorld(context.getSource().getServer()).orElseThrow();
            TeleportTarget warpTarget = worldData.getWarps().getDestinations().get(warpName);
            if (warpTarget != null) {
                return runPlayerTeleport(
                        context,
                        TeleportManager.TeleportType.WARP,
                        warpTarget,
                        () -> Optional.ofNullable(worldData.getWarps().getDestinations().get(warpName)),
                        true,
                        dest -> serverPlayer.sendSystemMessage(Component.literal(
                                String.format("Warping to: %s", warpName)))
                );
            } else {
                CommandUtil.commandFailure(
                        String.format("No Warps Found Named: %s", warpName), context);
                return 0;
            }
        } catch (Exception e) {
            CommandUtil.commandFailure("Error Occurred While Warping", context);
            return 0;
        }
    }

    private static int listWarps(CommandContext<CommandSourceStack> context) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            DataManager.getOrCreateWorld(
                    context.getSource().getServer()).orElseThrow()
                    .getWarps()
                    .getDestinations()
                    .keySet()
                    .forEach(w -> serverPlayer.sendSystemMessage(Component.literal(w)));
        } catch (Exception e) {
            CommandUtil.commandFailure("Error Occurred While Listing Warps", context);
            return 0;
        }
        return 1;
    }

    private static int setDefaultHome(CommandContext<CommandSourceStack> context) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            if (!canSetHome(serverPlayer, player, "home", context)) {
                return 0;
            }
            player.addHome("home", serverPlayer);
            CommandUtil.commandSuccess("Successfully set home", context);
            return 1;
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable to Set Home", context);
            return 0;
        }
    }

    private static int setHome(CommandContext<CommandSourceStack> context) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            String homeName = context.getArgument("home_name", String.class);
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            if (!canSetHome(serverPlayer, player, homeName, context)) {
                return 0;
            }
            player.addHome(homeName, serverPlayer);
            CommandUtil.commandSuccess(
                    String.format("Successfully added home: %s", homeName), context);
        }
        catch (Exception e){
            CommandUtil.commandFailure("Unable to Set Home", context);
            LOGGER.error("Error occurred while trying to set home: {}", e.toString());
        }
        return 1;
    }

    private static boolean canSetHome(
            ServerPlayer serverPlayer,
            PlayerData player,
            String homeName,
            CommandContext<CommandSourceStack> context
    ) {
        if (TeleportManager.isSetHomeBlocked(serverPlayer.level().dimension())) {
            context.getSource().sendFailure(Component.literal(
                    "You cannot set homes in " + TeleportManager.dimensionId(serverPlayer.level().dimension()) + "."));
            return false;
        }
        int maximumHomes = SyrupEssentialsConfig.get().teleportation().home().maxHomes();
        String normalizedName = homeName.toLowerCase(Locale.ROOT);
        boolean replacingExistingHome = player.getHomes().getDestinations().containsKey(normalizedName);

        if (!replacingExistingHome && maximumHomes >= 0
                && player.getHomes().getDestinations().size() >= maximumHomes) {
            CommandUtil.commandFailure("You have reached the maximum of " + maximumHomes + " homes.", context);
            return false;
        }
        return true;
    }

    private static int listHomes(CommandContext<CommandSourceStack> context) {
        try{
            CommandUtil.commandSuccess(
                    DataManager.getOrCreatePlayer(context.getSource().getPlayerOrException())
                            .orElseThrow()
                            .getHomes()
                            .listNames(),
                    context
            );

        }
        catch (Exception e) {
           CommandUtil.commandFailure("Unable To List Homes", context);
        }
        return 1;
    }

    private static int delDefaultHome(CommandContext<CommandSourceStack> context) {
        try{
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            Map<String, TeleportTarget> homes = player.getHomes().getDestinations();

            if(homes.size() == 1){
                player.getHomes().getDestinations().clear();
                CommandUtil.commandSuccess("Successfully removed home.", context);
                return 1;
            }
            CommandUtil.commandFailure("Please specify which home to delete. /delhome (name of home here)", context);
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable to delete home", context);
            LOGGER.error("Error deleting default home: {}", e.toString());
        }
        return 0;
    }

    private static int delHome(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            Map<String, TeleportTarget> homes = player.getHomes().getDestinations();
            String homeName = context.getArgument("home_name", String.class);
            if(!homes.containsKey(homeName)){
                CommandUtil.commandFailure("No home saved with name: "+homeName, context);
                return 0;
            }
            player.removeHome(homeName);

            if(player.getHomes().getDestinations().containsKey(homeName)){
                CommandUtil.commandFailure("Unable to delete home", context);
                return 0;
            }
            CommandUtil.commandSuccess("Successfully removed home with name: "+homeName, context);
            player.triggerUpdate();
            return 1;
        } catch (Exception e){
            CommandUtil.commandFailure("Unable to delete home", context);
            LOGGER.error("Error occurred while deleting a player home: ", e);
        }
        return 0;
    }

    private static Optional<TeleportTarget> resolveDefaultHomeTarget(PlayerData player) {
        Map<String, TeleportTarget> homes = player.getHomes().getDestinations();
        if (homes.size() == 1) {
            return Optional.of(homes.get(homes.keySet().iterator().next()));
        }
        return Optional.ofNullable(homes.get("home"));
    }

    private record HomeTargetPlayer(UUID id, String name) {
    }

    private static CompletableFuture<Suggestions> suggestOnlinePlayerNames(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        List<String> names = context.getSource().getServer().getPlayerList().getPlayers().stream()
                .map(player -> player.getName().getString())
                .toList();
        return SharedSuggestionProvider.suggest(names, builder);
    }

    private static CompletableFuture<Suggestions> suggestHomesFor(
            CommandContext<CommandSourceStack> context,
            SuggestionsBuilder builder
    ) {
        try {
            String playerInput = StringArgumentType.getString(context, "player");
            MinecraftServer server = context.getSource().getServer();
            Optional<HomeTargetPlayer> target = resolveHomeTarget(server, playerInput);
            if (target.isEmpty()) {
                return builder.buildFuture();
            }
            Optional<PlayerData> data = DataManager.getSavedPlayerData(server, target.get().id());
            if (data.isEmpty()) {
                return builder.buildFuture();
            }
            return SharedSuggestionProvider.suggest(data.get().getHomes().getDestinations().keySet(), builder);
        } catch (Exception ignored) {
            return builder.buildFuture();
        }
    }

    private static Optional<HomeTargetPlayer> resolveHomeTarget(MinecraftServer server, String input) {
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            String name = online.getName().getString();
            if (name.equalsIgnoreCase(input)) {
                return Optional.of(new HomeTargetPlayer(online.getUUID(), name));
            }
        }
        try {
            UUID parsedId = UUID.fromString(input);
            ServerPlayer online = server.getPlayerList().getPlayer(parsedId);
            if (online != null) {
                return Optional.of(new HomeTargetPlayer(parsedId, online.getName().getString()));
            }
            Optional<PlayerData> saved = DataManager.getSavedPlayerData(server, parsedId);
            if (saved.isPresent()) {
                return Optional.of(new HomeTargetPlayer(parsedId, saved.get().getPlayerName()));
            }
            if (isKnownPlayerFile(server, parsedId)) {
                return Optional.of(new HomeTargetPlayer(parsedId, parsedId.toString()));
            }
            return Optional.empty();
        } catch (IllegalArgumentException ignored) {
        }

        Optional<HomeTargetPlayer> cached = findCachedHomeProfile(server, input);
        if (cached.isPresent()) {
            HomeTargetPlayer found = cached.get();
            if (DataManager.getSavedPlayerData(server, found.id()).isPresent()
                    || isKnownPlayerFile(server, found.id())) {
                return Optional.of(found);
            }
        }
        return Optional.empty();
    }

    private static Optional<HomeTargetPlayer> findCachedHomeProfile(MinecraftServer server, String input) {
        //? if >=1.21.11 {
        /*return server.services().nameToIdCache().get(input)
                .map(profile -> new HomeTargetPlayer(profile.id(), profile.name()));
        *///?} else {
        var cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(input)
                .map(profile -> new HomeTargetPlayer(profile.getId(), profile.getName()));
        //?}
    }

    private static boolean isKnownPlayerFile(MinecraftServer server, UUID playerId) {
        return Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(playerId + ".dat"));
    }

    private static int homeFor(CommandContext<CommandSourceStack> context, String playerInput, String requestedName) {
        ServerPlayer caller = context.getSource().getPlayer();
        if (caller == null) {
            context.getSource().sendFailure(Component.literal("Only a player can use this command."));
            return 0;
        }
        MinecraftServer server = context.getSource().getServer();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            context.getSource().sendFailure(Component.literal(target.name() + " has no homes set."));
            return 0;
        }

        Map<String, TeleportTarget> homes = dataOpt.get().getHomes().getDestinations();
        String resolvedName;
        TeleportTarget destination;
        if (requestedName != null) {
            resolvedName = requestedName;
            destination = homes.get(requestedName);
            if (destination == null) {
                context.getSource().sendFailure(Component.literal(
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
                context.getSource().sendFailure(Component.literal(
                        target.name() + " has no default home set. Specify a home name."));
                return 0;
            }
        }

        teleportPlayer(destination, caller, true);
        String finalName = resolvedName;
        context.getSource().sendSuccess(
                () -> Component.literal("Teleported to " + target.name() + "'s home '" + finalName + "'."), false);
        return 1;
    }

    private static int setHomeFor(CommandContext<CommandSourceStack> context, String playerInput, String homeName) {
        ServerPlayer caller = context.getSource().getPlayer();
        if (caller == null) {
            context.getSource().sendFailure(Component.literal("Only a player can use this command."));
            return 0;
        }
        MinecraftServer server = context.getSource().getServer();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        PlayerData data = DataManager.getSavedPlayerData(server, target.id())
                .orElseGet(() -> new PlayerData(target.id(), target.name()));
        data.addHome(homeName, caller);
        if (!DataManager.savePlayerData(data)) {
            context.getSource().sendFailure(Component.literal("Could not save home for " + target.name() + "."));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Set home '" + homeName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int delHomeFor(CommandContext<CommandSourceStack> context, String playerInput, String requestedName) {
        MinecraftServer server = context.getSource().getServer();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            context.getSource().sendFailure(Component.literal(target.name() + " has no homes set."));
            return 0;
        }
        PlayerData data = dataOpt.get();
        Map<String, TeleportTarget> homes = data.getHomes().getDestinations();

        String removedName;
        if (requestedName != null) {
            if (!homes.containsKey(requestedName)) {
                context.getSource().sendFailure(Component.literal(
                        target.name() + " has no home named '" + requestedName + "'."));
                return 0;
            }
            removedName = requestedName;
        } else if (homes.size() == 1) {
            removedName = homes.keySet().iterator().next();
        } else {
            context.getSource().sendFailure(Component.literal(
                    "Please specify which home to delete: /delhomefor " + target.name() + " <home_name>"));
            return 0;
        }

        data.removeHome(removedName);
        if (!DataManager.savePlayerData(data)) {
            context.getSource().sendFailure(Component.literal("Could not save home deletion for " + target.name() + "."));
            return 0;
        }
        String finalName = removedName;
        context.getSource().sendSuccess(
                () -> Component.literal("Deleted home '" + finalName + "' for " + target.name() + "."), true);
        return 1;
    }

    private static int listHomesFor(CommandContext<CommandSourceStack> context, String playerInput) {
        MinecraftServer server = context.getSource().getServer();
        Optional<HomeTargetPlayer> resolved = resolveHomeTarget(server, playerInput);
        if (resolved.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Player '" + playerInput + "' was not found."));
            return 0;
        }
        HomeTargetPlayer target = resolved.get();
        Optional<PlayerData> dataOpt = DataManager.getSavedPlayerData(server, target.id());
        if (dataOpt.isEmpty() || dataOpt.get().getHomes().getDestinations().isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal(target.name() + " has no homes set."), false);
            return 1;
        }
        List<String> names = new ArrayList<>(dataOpt.get().getHomes().getDestinations().keySet());
        names.sort(String.CASE_INSENSITIVE_ORDER);
        String summary = "Homes for " + target.name() + " (" + names.size() + "): " + String.join(", ", names);
        context.getSource().sendSuccess(() -> Component.literal(summary), false);
        return names.size();
    }

    private static int home(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            Optional<TeleportTarget> homeTarget = resolveDefaultHomeTarget(player);
            if (homeTarget.isPresent()) {
                return runPlayerTeleport(
                        context,
                        TeleportManager.TeleportType.HOME,
                        homeTarget.get(),
                        () -> resolveDefaultHomeTarget(player),
                        true,
                        dest -> { }
                );
            } else {
                CommandUtil.commandFailure("No default home set.", context);
            }
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable To Teleport player to desired home.", context);
        }
        return 0;
    }

    private static int namedHome(CommandContext<CommandSourceStack> context) {
        try {
            ServerPlayer serverPlayer = context.getSource().getPlayerOrException();
            PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
            String homeName = context.getArgument("home_name", String.class);
            TeleportTarget homeTarget = player.getHomes().getDestinations().get(homeName);
            if (homeTarget != null) {
                return runPlayerTeleport(
                        context,
                        TeleportManager.TeleportType.HOME,
                        homeTarget,
                        () -> Optional.ofNullable(player.getHomes().getDestinations().get(homeName)),
                        true,
                        dest -> { }
                );
            } else {
                CommandUtil.commandFailure(String.format("No home with name: %s", homeName), context);
            }
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable To Teleport player to desired home.", context);
        }
        return 0;
    }

    private static int tpaDeny(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.denyTeleportRequest(context.getSource().getPlayerOrException());
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaDenyPlayer(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.denyTeleportRequestPlayer(
                    context.getSource().getPlayerOrException(),
                    EntityArgument.getPlayer(context, "player"));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAccept(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.approveTeleportRequest(context.getSource().getPlayerOrException());
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAcceptPlayer(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.approveTeleportRequestPlayer(
                    context.getSource().getPlayerOrException(),
                    EntityArgument.getPlayer(context, "player"));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaAcceptPlayerUUID(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.approveTeleportRequestPlayer(
                    context.getSource().getPlayerOrException(),
                    context.getSource().getServer().getPlayerList().getPlayer(UuidArgument.getUuid(context, "UUID")));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpaDenyPlayerUUID(CommandContext<CommandSourceStack> context) {
        try {
            return TeleportManager.denyTeleportRequestPlayer(
                    context.getSource().getPlayerOrException(),
                    context.getSource().getServer().getPlayerList().getPlayer(UuidArgument.getUuid(context, "UUID")));
        } catch (Exception e) {
            return 0;
        }
    }

    private static int tpa(CommandContext<CommandSourceStack> context) {
        return sendTpaRequest(context, false);
    }

    private static int tpahere(CommandContext<CommandSourceStack> context) {
        return sendTpaRequest(context, true);
    }

    private static int sendTpaRequest(CommandContext<CommandSourceStack> context, boolean tpaHere) {
        String actionName = tpaHere ? "Teleport-Here" : "TPA";
        try {
            ServerPlayer sender = context.getSource().getPlayerOrException();
            ServerPlayer target = EntityArgument.getPlayer(context, "player");
            int result = tpaHere
                    ? TeleportManager.tpaHereRequest(
                            context.getSource(), sender, context.getSource().getServer(), target.getName().getString())
                    : TeleportManager.tpaRequest(
                            context.getSource(), sender, context.getSource().getServer(), target.getName().getString());
            if (result == 1) {
                CommandUtil.commandSuccess("Sending " + actionName + " Request..", context);
            }
            return result;
        } catch (Exception e) {
            CommandUtil.commandFailure("Unable To Process " + actionName + " Request.", context);
            LOGGER.error("Error processing {} Request.", actionName, e);
            return 0;
        }
    }
}
