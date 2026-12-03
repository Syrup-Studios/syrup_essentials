package net.syrupstudios.syrupessentials.mixin;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.syrupstudios.syrupessentials.commands.MiscellaneousCommands;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerNicknameMixin {
    @Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
    private void syrupEssentials$tabNickname(CallbackInfoReturnable<Component> callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        Component tabName = callback.getReturnValue();
        if (tabName == null) {
            callback.setReturnValue(player.getDisplayName());
            return;
        }
        Component displayName = player.getDisplayName();
        if (tabName.equals(displayName)) return;

        PlayerData data = DataManager.getOrCreatePlayer(player).orElse(null);
        if (data != null && data.getNickname() != null && !data.getNickname().isBlank()) {
            tabName = MiscellaneousCommands.formatNickname(data.getNickname(), tabName.getStyle());
        }
        callback.setReturnValue(MiscellaneousCommands.decoratePlayerName(player.getUUID(), tabName));
    }
}
