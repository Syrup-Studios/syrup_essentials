package net.syrupstudios.syrupessentials;

import net.syrupstudios.syrupessentials.commands.AdminCommands;
import net.syrupstudios.syrupessentials.commands.ConfigCommands;
import net.syrupstudios.syrupessentials.commands.InventoryCommands;
import net.syrupstudios.syrupessentials.commands.KitCommands;
import net.syrupstudios.syrupessentials.commands.MiscellaneousCommands;
import net.syrupstudios.syrupessentials.commands.MuteCommands;
import net.syrupstudios.syrupessentials.commands.OfflineTeleportCommands;
import net.syrupstudios.syrupessentials.commands.PlayerAbilityCommands;
import net.syrupstudios.syrupessentials.commands.TeleportCommands;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syrupessentials.util.KitManager;
import net.syrupstudios.syrupessentials.util.MuteManager;
import net.syrupstudios.syrupessentials.util.TeleportManager;
import net.syrupstudios.syruplibrary.api.SyrupPlugin;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.event.SyrupChatEvent;
import net.syrupstudios.syruplibrary.api.event.SyrupCommandEvent;
import net.syrupstudios.syruplibrary.api.event.SyrupDisplayNameEvent;
import net.syrupstudios.syruplibrary.api.event.SyrupEvents;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SyrupEssentialsPlugin implements SyrupPlugin {
    private static final String MOD_ID = "syrup_essentials";
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");

    private static DataManager dataManager;
    private static TeleportManager teleportManager;

    @Override
    public void onInitialize() {
        LOGGER.info("Initializing Syrup Essentials");
        SyrupEssentialsConfig.initialize();

        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                TeleportCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                OfflineTeleportCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                AdminCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                PlayerAbilityCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                MuteCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                InventoryCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                KitCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials",
                SyrupEssentialsConfig.get().registerToNamespace(),
                SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
                MiscellaneousCommands::register);
        SyrupCommandRegistrar.register(MOD_ID, "syrupessentials", true, false, ConfigCommands::register);

        SyrupEvents.SERVER_STARTED.register(SyrupEssentialsPlugin::serverStarted);
        SyrupEvents.SERVER_TICK.register(SyrupEssentialsPlugin::tick);
        SyrupEvents.SERVER_STOPPING.register(SyrupEssentialsPlugin::serverStopping);
        SyrupEvents.PLAYER_JOIN.register(SyrupEssentialsPlugin::playerJoin);
        SyrupEvents.PLAYER_LEAVE.register(SyrupEssentialsPlugin::playerLeave);
        SyrupEvents.PLAYER_DEATH.register(SyrupEssentialsPlugin::saveDeathLocation);
        SyrupEvents.PLAYER_RESPAWN.register(SyrupEssentialsPlugin::applySavedAbilities);
        SyrupEvents.PLAYER_GAME_MODE_CHANGE.register(SyrupEssentialsPlugin::applySavedAbilities);
        SyrupEvents.PLAYER_VANILLA_TELEPORT.register(SyrupEssentialsPlugin::recordVanillaTeleport);
        SyrupEvents.PLAYER_CHAT.register(SyrupEssentialsPlugin::onPlayerChat);
        SyrupEvents.COMMAND_EXECUTE.register(SyrupEssentialsPlugin::onCommandExecute);
        SyrupEvents.PLAYER_DISPLAY_NAME.register(SyrupEssentialsPlugin::onDisplayName);
    }

    private static void serverStarted(SyrupServer server) {
        dataManager = new DataManager(server);
        teleportManager = new TeleportManager();
        try {
            dataManager.loadWorld();
        } catch (Exception e) {
            LOGGER.error("Error Loading World: {}", server.levelName(), e);
        }
        KitManager.load(server);
    }

    private static void tick(SyrupServer server) {
        dataManager.onServerTick(SyrupEssentialsConfig.get().persistence().autosaveIntervalTicks());
        teleportManager.onServerTick(server);
    }

    private static void serverStopping(SyrupServer server) {
        for (SyrupPlayer online : server.onlinePlayers()) {
            DataManager.getOrCreatePlayer(online)
                    .ifPresent(data -> data.updateLastLocation(online.location()));
        }
        dataManager.saveWorld();
        dataManager.savePlayers();
        dataManager.flush();
        teleportManager.flush();
        KitManager.flush();
        MiscellaneousCommands.clearAllStatuses();
    }

    private static void playerJoin(SyrupPlayer player) {
        try {
            dataManager.loadPlayer(player);
            MuteManager.onPlayerJoin(player);
            OfflineTeleportCommands.onPlayerJoin(player);
            KitManager.grantAutoKitsOnJoin(player);
            applySavedAbilities(player);
            player.refreshDisplayName();
        } catch (Exception e) {
            LOGGER.error("Error Loading Player: {}", player.name(), e);
        }
    }

    private static void applySavedAbilities(SyrupPlayer player) {
        DataManager.getOrCreatePlayer(player)
                .ifPresent(data -> PlayerAbilityCommands.applySavedAbilities(player, data));
    }

    private static void playerLeave(SyrupPlayer player) {
        TeleportManager.cancelWarmup(player.uuid());
        MiscellaneousCommands.clearStatuses(player.uuid());
        try {
            PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
            data.updateLastLocation(player.location());
            dataManager.savePlayer(data);
        } catch (Exception e) {
            LOGGER.error("Error Saving Player: {}", player.name(), e);
        }
    }

    private static void onPlayerChat(SyrupChatEvent event) {
        if (MuteManager.checkAndNotifyMuted(event.player().server(), event.player())) {
            event.cancel();
        }
    }

    private static void onCommandExecute(SyrupCommandEvent event) {
        event.source().player().ifPresent(player -> {
            if (MuteManager.shouldBlockCommand(player.server(), player, event.command())) {
                event.cancel();
            }
        });
    }

    private static void onDisplayName(SyrupDisplayNameEvent event) {
        SyrupPlayer player = event.player();
        DataManager.getOrCreatePlayer(player).ifPresent(data -> {
            String nickname = data.getNickname();
            if (nickname != null && !nickname.isBlank()) {
                event.setNickname(MiscellaneousCommands.formatNickname(nickname));
            }
        });
        MiscellaneousCommands.statusPrefix(player.uuid()).ifPresent(event::prependPrefix);
    }

    private static void saveDeathLocation(SyrupPlayer player) {
        SyrupEssentialsConfig.Back back = SyrupEssentialsConfig.get().teleportation().back();
        if (!back.saveDeaths()) {
            return;
        }
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.addDeathLocation(player.location(), back.maxHistory());
    }

    private static void recordVanillaTeleport(SyrupPlayer player) {
        SyrupEssentialsConfig.Back back = SyrupEssentialsConfig.get().teleportation().back();
        if (back.onlyOnDeath()) {
            return;
        }
        DataManager.getOrCreatePlayer(player)
                .ifPresent(data -> data.addTeleportHistory(player.location(), back.maxHistory()));
    }
}
