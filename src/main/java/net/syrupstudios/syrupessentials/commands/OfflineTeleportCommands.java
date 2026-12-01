package net.syrupstudios.syrupessentials.commands;

import com.mojang.logging.LogUtils;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.LevelResource;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syruplibrary.teleport.TeleportTarget;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.util.DataManager;

import java.util.Optional;
import java.util.UUID;
import java.nio.file.Files;
import org.slf4j.Logger;

public final class OfflineTeleportCommands {
    private static final double MAX_COORDINATE = 30_000_000;
    private static final Logger LOGGER = LogUtils.getLogger();

    private OfflineTeleportCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("tp_offline", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().tpOffline().enabled(),
                command -> command
                        .then(Commands.literal("name").then(Commands.argument("player", StringArgumentType.word())
                                .then(Commands.argument("position", Vec3Argument.vec3(true))
                                        .executes(OfflineTeleportCommands::queueByName))))
                        .then(Commands.literal("id").then(Commands.argument("player", UuidArgument.uuid())
                                .then(Commands.argument("position", Vec3Argument.vec3(true))
                                        .executes(OfflineTeleportCommands::queueById)))));
    }

    private static int queueByName(CommandContext<CommandSourceStack> context) {
        MinecraftServer server = context.getSource().getServer();
        String input = StringArgumentType.getString(context, "player");
        Optional<UUID> playerId = resolvePlayerId(server, input);
        if (playerId.isEmpty()) {
            context.getSource().sendFailure(Component.literal("Unknown player name."));
            return 0;
        }
        if (!isKnownPlayer(server, playerId.get())) {
            context.getSource().sendFailure(Component.literal("No saved player data exists for that name."));
            return 0;
        }
        return queueTeleport(context, playerId.get(), input);
    }

    private static int queueById(CommandContext<CommandSourceStack> context) {
        UUID playerId = UuidArgument.getUuid(context, "player");
        MinecraftServer server = context.getSource().getServer();
        if (!isKnownPlayer(server, playerId)) {
            context.getSource().sendFailure(Component.literal("No saved player data exists for that UUID."));
            return 0;
        }
        return queueTeleport(context, playerId, playerId.toString());
    }

    private static int queueTeleport(CommandContext<CommandSourceStack> context, UUID id, String input) {
        MinecraftServer server = context.getSource().getServer();
        if (server.getPlayerList().getPlayer(id) != null) {
            context.getSource().sendFailure(Component.literal("That player is online."));
            return 0;
        }

        Vec3 position = Vec3Argument.getVec3(context, "position");
        if (!isValidPosition(position)) {
            context.getSource().sendFailure(Component.literal("Position is outside the supported world range."));
            return 0;
        }

        if (!DataManager.setPendingTeleport(server, id,
                new TeleportTarget(context.getSource().getLevel().dimension(), position, 0.0f, 0.0f))) {
            context.getSource().sendFailure(Component.literal("Could not save the offline teleport."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Queued offline teleport for " + input + "."), true);
        return 1;
    }

    public static void onPlayerJoin(ServerPlayer player) {
        MinecraftServer server = ((ServerLevel) player.level()).getServer();
        DataManager.getPendingTeleport(player.getUUID()).ifPresent(target -> {
            ServerLevel destination = server.getLevel(target.dimension());
            if (destination == null || !isValidPosition(target.position())) return;
            try {
                //? if >=1.21.11 {
                /*if (!player.teleportTo(destination, target.position().x, target.position().y, target.position().z,
                        java.util.Set.of(), player.getYRot(), player.getXRot(), true)) return;
                *///?} else {
                player.teleportTo(destination, target.position().x, target.position().y, target.position().z,
                        player.getYRot(), player.getXRot());
                //?}
                DataManager.clearPendingTeleport(server, player.getUUID());
            } catch (Exception e) {
                LOGGER.error("Could not apply queued offline teleport for {}", player.getUUID(), e);
            }
        });
    }

    private static Optional<UUID> resolvePlayerId(MinecraftServer server, String input) {
        //? if >=1.21.11 {
        /*return server.services().nameToIdCache().get(input).map(profile -> profile.id());
        *///?} else {
        var cache = server.getProfileCache();
        return cache == null ? Optional.empty() : cache.get(input).map(profile -> profile.getId());
        //?}
    }

    private static boolean isKnownPlayer(MinecraftServer server, UUID playerId) {
        return Files.exists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(playerId + ".dat"));
    }

    private static boolean isValidPosition(Vec3 position) {
        return Double.isFinite(position.x) && Double.isFinite(position.y) && Double.isFinite(position.z)
                && Math.abs(position.x) <= MAX_COORDINATE
                && Math.abs(position.y) <= MAX_COORDINATE
                && Math.abs(position.z) <= MAX_COORDINATE;
    }
}
