package net.syrupstudios.syrupessentials.mixin;

import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import net.syrupstudios.syrupessentials.util.MuteManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
//? if >=1.21.1 {
/*import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else {
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?}

/** Blocks configured chat commands executed by muted players. */
@Mixin(Commands.class)
public abstract class CommandsMuteMixin {
    @Inject(method = "performCommand", at = @At("HEAD"), cancellable = true)
    //? if >=1.21.1 {
    /*private void syrupEssentials$onPerformCommand(
            ParseResults<CommandSourceStack> parseResults,
            String command,
            CallbackInfo ci
    ) {
        CommandSourceStack source = parseResults.getContext().getSource();
        ServerPlayer player = source.getPlayer();
        if (player != null && MuteManager.shouldBlockCommand(source.getServer(), player, command)) {
            ci.cancel();
        }
    }
    *///?} else {
    private void syrupEssentials$onPerformCommand(
            ParseResults<CommandSourceStack> parseResults,
            String command,
            CallbackInfoReturnable<Integer> cir
    ) {
        CommandSourceStack source = parseResults.getContext().getSource();
        ServerPlayer player = source.getPlayer();
        if (player != null && MuteManager.shouldBlockCommand(source.getServer(), player, command)) {
            cir.setReturnValue(0);
        }
    }
    //?}
}
