package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.server.SyrupProfile;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import net.syrupstudios.syruplibrary.api.world.SyrupTeleportResult;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.UUID;

public final class OfflineTeleportCommands {
    private static final double MAX_COORDINATE = 30_000_000;
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");

    private OfflineTeleportCommands() {
    }

    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("tp_offline", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().teleportation().tpOffline().enabled(),
                command -> command
                        .then(SyrupCommandBuilders.literal("name")
                                .then(SyrupCommandBuilders.argument("player", StringArgumentType.word())
                                        .then(SyrupCommandBuilders.argument("position", SyrupArguments.position())
                                                .executes(OfflineTeleportCommands::queueByName))))
                        .then(SyrupCommandBuilders.literal("id")
                                .then(SyrupCommandBuilders.argument("player", SyrupArguments.uuid())
                                        .then(SyrupCommandBuilders.argument("position", SyrupArguments.position())
                                                .executes(OfflineTeleportCommands::queueById)))));
    }

    private static int queueByName(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        SyrupServer server = context.getSource().server();
        String input = StringArgumentType.getString(context, "player");
        Optional<UUID> playerId = server.cachedProfile(input).map(SyrupProfile::uuid);
        if (playerId.isEmpty()) {
            context.getSource().sendFailure(Component.text("Unknown player name."));
            return 0;
        }
        if (!server.hasPlayerData(playerId.get())) {
            context.getSource().sendFailure(Component.text("No saved player data exists for that name."));
            return 0;
        }
        return queueTeleport(context, playerId.get(), input);
    }

    private static int queueById(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        UUID playerId = SyrupArguments.getUuid(context, "player");
        SyrupServer server = context.getSource().server();
        if (!server.hasPlayerData(playerId)) {
            context.getSource().sendFailure(Component.text("No saved player data exists for that UUID."));
            return 0;
        }
        return queueTeleport(context, playerId, playerId.toString());
    }

    private static int queueTeleport(CommandContext<SyrupCommandSource> context, UUID id, String input)
            throws CommandSyntaxException {
        SyrupServer server = context.getSource().server();
        if (server.player(id).isPresent()) {
            context.getSource().sendFailure(Component.text("That player is online."));
            return 0;
        }

        SyrupLocation position = SyrupArguments.getPosition(context, "position");
        if (!isValidPosition(position)) {
            context.getSource().sendFailure(Component.text("Position is outside the supported world range."));
            return 0;
        }

        SyrupLocation target = new SyrupLocation(
                position.dimension(), position.x(), position.y(), position.z(), 0.0f, 0.0f);
        if (!DataManager.setPendingTeleport(server, id, target)) {
            context.getSource().sendFailure(Component.text("Could not save the offline teleport."));
            return 0;
        }
        context.getSource().sendSuccess(Component.text("Queued offline teleport for " + input + "."), true);
        return 1;
    }

    public static void onPlayerJoin(SyrupPlayer player) {
        DataManager.getPendingTeleport(player.uuid()).ifPresent(target -> {
            if (!isValidPosition(target)) {
                return;
            }
            try {
                SyrupLocation current = player.location();
                SyrupLocation destination = new SyrupLocation(
                        target.dimension(),
                        target.x(),
                        target.y(),
                        target.z(),
                        current.yaw(),
                        current.pitch()
                );
                if (player.teleport(destination) == SyrupTeleportResult.SUCCESS) {
                    DataManager.clearPendingTeleport(player.server(), player.uuid());
                }
            } catch (Exception e) {
                LOGGER.error("Could not apply queued offline teleport for {}", player.uuid(), e);
            }
        });
    }

    private static boolean isValidPosition(SyrupLocation position) {
        return Double.isFinite(position.x()) && Double.isFinite(position.y()) && Double.isFinite(position.z())
                && Math.abs(position.x()) <= MAX_COORDINATE
                && Math.abs(position.y()) <= MAX_COORDINATE
                && Math.abs(position.z()) <= MAX_COORDINATE;
    }
}
