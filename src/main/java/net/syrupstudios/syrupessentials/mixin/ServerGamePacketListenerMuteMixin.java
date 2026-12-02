package net.syrupstudios.syrupessentials.mixin;

import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.syrupstudios.syrupessentials.util.MuteManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppresses chat broadcast for muted players after signed message validation. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMuteMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "broadcastChatMessage", at = @At("HEAD"), cancellable = true)
    private void syrupEssentials$onBroadcastChatMessage(PlayerChatMessage message, CallbackInfo ci) {
        if (this.player == null) {
            return;
        }
        MinecraftServer server = ((ServerLevel) this.player.level()).getServer();
        if (MuteManager.checkAndNotifyMuted(server, this.player)) {
            ci.cancel();
        }
    }
}
