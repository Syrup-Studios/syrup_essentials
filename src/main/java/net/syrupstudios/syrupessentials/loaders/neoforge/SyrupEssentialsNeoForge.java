package net.syrupstudios.syrupessentials.loaders.neoforge;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.syrupstudios.syrupessentials.SyrupEssentials;

@Mod(SyrupEssentials.MOD_ID)
public final class SyrupEssentialsNeoForge {
    public SyrupEssentialsNeoForge(IEventBus modEventBus) {
        modEventBus.addListener(this::commonSetup);
        NeoForge.EVENT_BUS.register(this);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(SyrupEssentials::initialize);
    }

    @SubscribeEvent
    public void serverStarted(ServerStartedEvent event) {
        SyrupEssentials.serverStarted(event.getServer());
    }

    @SubscribeEvent
    public void serverTick(ServerTickEvent.Pre event) {
        SyrupEssentials.tick(event.getServer());
    }

    @SubscribeEvent
    public void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SyrupEssentials.playerJoin(player);
        }
    }

    @SubscribeEvent
    public void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SyrupEssentials.playerLeave(player);
        }
    }

    @SubscribeEvent
    public void playerDied(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SyrupEssentials.saveDeathLocation(player);
        }
    }

    @SubscribeEvent
    public void serverStopping(ServerStoppingEvent event) {
        SyrupEssentials.serverStopping(event.getServer());
    }
}
