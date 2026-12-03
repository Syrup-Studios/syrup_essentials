package net.syrupstudios.syrupessentials;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.syrupstudios.syruplibrary.SyrupLibrary;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syruplibrary.teleport.SyrupTeleports;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SyrupEssentials {
	public static final String MOD_ID = "syrup_essentials";
	private static DataManager dataManager;
	private static TeleportManager teleportManager;
	private static boolean initialized;

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static synchronized void initialize() {
		if (initialized) {
			return;
		}
		initialized = true;
		LOGGER.info("Initializing Syrup Essentials");
		SyrupLibrary.initialize();
		SyrupEssentialsConfig.initialize();
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				TeleportCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				MiscellaneousCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials", true, false, ConfigCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				AdminCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				InventoryCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				PlayerAbilityCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				OfflineTeleportCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				MuteCommands::register);
		SyrupCommands.register(MOD_ID, "syrupessentials",
				SyrupEssentialsConfig.get().registerToNamespace(),
				SyrupEssentialsConfig.get().registerAliasAsWellAsNamespace(),
				KitCommands::register);
	}

	public static void serverStarted(MinecraftServer server) {
		dataManager = new DataManager(server);
		teleportManager = new TeleportManager();
		createWorld(server);
		KitManager.load(server);
	}

	public static void saveDeathLocation(ServerPlayer player) {
		if (!SyrupEssentialsConfig.get().teleportation().back().saveDeaths()) {
			return;
		}
		PlayerData playerData = DataManager.getOrCreatePlayer(player).orElseThrow();
		playerData.addDeathLocation(SyrupTeleports.capture(player));
	}

	public static void playerJoin(ServerPlayer player) {
		try {
			dataManager.loadPlayer(player);
			MuteManager.onPlayerJoin(player);
			OfflineTeleportCommands.onPlayerJoin(player);
			KitManager.grantAutoKitsOnJoin(player);
			PlayerAbilityCommands.applySavedAbilities(player, DataManager.getOrCreatePlayer(player).orElseThrow());
			((net.minecraft.server.level.ServerLevel) player.level()).getServer().getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket(
					net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME,
					player));
		}
		catch (Exception e) {
			LOGGER.error("Error Loading Player: {}", player.getDisplayName().getString(), e);
		}
	}

	private static void createWorld(MinecraftServer server){
		try {
			dataManager.loadWorld(server);
		} catch (Exception e) {
			LOGGER.error("Error Loading World: {}", server.getWorldData().getLevelName(), e);
		}
	}

	public static void playerLeave(ServerPlayer player) {
		MinecraftServer server = ((net.minecraft.server.level.ServerLevel) player.level()).getServer();
		if (!server.isSameThread()) {
			server.execute(() -> playerLeave(player));
			return;
		}
		TeleportManager.cancelWarmup(player.getUUID());
		try {
			PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
			data.updateLastLocation(SyrupTeleports.capture(player));
			dataManager.savePlayer(data);
		}
		catch (Exception e) {
			LOGGER.error("Error Saving Player: {}", player.getDisplayName().getString(), e);
		}
	}

	public static void tick(MinecraftServer minecraftServer) {
		dataManager.onServerTick();
		teleportManager.onServerTick(minecraftServer);
	}

	public static void serverStopping(MinecraftServer server) {
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			DataManager.getOrCreatePlayer(online)
					.ifPresent(data -> data.updateLastLocation(SyrupTeleports.capture(online)));
		}
		dataManager.saveWorld(server);
		dataManager.savePlayers(server);
		dataManager.flush();
		teleportManager.flush();
		KitManager.flush();
		MiscellaneousCommands.clearAllStatuses();
	}
}
