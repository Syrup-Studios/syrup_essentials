package net.syrupstudios.syrupessentials.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.syrupstudios.syrupessentials.commands.MiscellaneousCommands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class PlayerListStatusMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void syrupEssentials$clearPlayerStatuses(ServerPlayer player, CallbackInfo callback) {
        MiscellaneousCommands.clearStatuses(player.getUUID());
    }
}
