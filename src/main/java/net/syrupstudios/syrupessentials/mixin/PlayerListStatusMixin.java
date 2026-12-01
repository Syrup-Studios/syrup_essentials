package net.syrupstudios.syrupessentials.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
//? if >=1.21.1 {
/*import net.minecraft.world.entity.Entity;
*///?}
import net.syrupstudios.syrupessentials.commands.MiscellaneousCommands;
import net.syrupstudios.syrupessentials.commands.PlayerAbilityCommands;
import net.syrupstudios.syrupessentials.util.DataManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerList.class)
public abstract class PlayerListStatusMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void syrupEssentials$clearPlayerStatuses(ServerPlayer player, CallbackInfo callback) {
        MiscellaneousCommands.clearStatuses(player.getUUID());
    }

    //? if >=1.21.1 {
    /*@Inject(method = "respawn", at = @At("RETURN"))
    private void syrupEssentials$restoreSavedAbilitiesOnRespawn(ServerPlayer player, boolean keepAllPlayerData,
                                                                Entity.RemovalReason removalReason,
                                                                CallbackInfoReturnable<ServerPlayer> callback) {
        ServerPlayer respawned = callback.getReturnValue();
        if (respawned != null) {
            DataManager.getOrCreatePlayer(respawned).ifPresent(data -> PlayerAbilityCommands.applySavedAbilities(respawned, data));
        }
    }
    *///?} else {
    @Inject(method = "respawn", at = @At("RETURN"))
    private void syrupEssentials$restoreSavedAbilitiesOnRespawn(ServerPlayer player, boolean keepAllPlayerData,
                                                                CallbackInfoReturnable<ServerPlayer> callback) {
        ServerPlayer respawned = callback.getReturnValue();
        if (respawned != null) {
            DataManager.getOrCreatePlayer(respawned).ifPresent(data -> PlayerAbilityCommands.applySavedAbilities(respawned, data));
        }
    }
    //?}
}
