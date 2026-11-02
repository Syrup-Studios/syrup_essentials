package net.syrupstudios.syrupessentials.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.syrupstudios.syrupessentials.commands.PlayerAbilityCommands;
import net.syrupstudios.syrupessentials.util.DataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerAbilitiesMixin {
    @Inject(method = "setGameMode", at = @At("TAIL"))
    private void syrupEssentials$restoreSavedAbilities(GameType gameType, CallbackInfoReturnable<Boolean> callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        DataManager.getOrCreatePlayer(player).ifPresent(data -> PlayerAbilityCommands.applySavedAbilities(player, data));
    }
}
