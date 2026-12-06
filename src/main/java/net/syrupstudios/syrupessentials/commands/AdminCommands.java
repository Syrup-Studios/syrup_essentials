package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;

import java.util.Optional;

public final class AdminCommands {
    private AdminCommands() {
    }

    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("invsee", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().invsee().enabled(),
                command -> command.then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                        .executes(AdminCommands::invsee)));
        registrar.command("heal", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().heal().enabled(),
                command -> command.executes(AdminCommands::healSelf)
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(AdminCommands::healTarget)));
        registrar.command("feed", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().feed().enabled(),
                command -> command.executes(AdminCommands::feedSelf)
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(AdminCommands::feedTarget)));
        registrar.command("extinguish", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().extinguish().enabled(),
                command -> command.executes(AdminCommands::extinguishSelf)
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(AdminCommands::extinguishTarget)));
    }

    private static int healSelf(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> heal(context, target)).orElse(0);
    }

    private static int healTarget(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return heal(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int heal(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        if (!player.isAlive()) {
            context.getSource().sendFailure(Component.text("Cannot heal a dead player."));
            return 0;
        }
        player.setHealth(player.maxHealth());
        player.setFoodLevel(20);
        player.setSaturation(20.0F);
        player.clearFire();
        context.getSource().sendSuccess(Component.text("Healed " + player.name() + "."), true);
        return 1;
    }

    private static int feedSelf(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> feed(context, target)).orElse(0);
    }

    private static int feedTarget(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return feed(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int feed(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        player.setFoodLevel(20);
        player.setSaturation(20.0F);
        context.getSource().sendSuccess(Component.text("Fed " + player.name() + "."), true);
        return 1;
    }

    private static int extinguishSelf(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> extinguish(context, target)).orElse(0);
    }

    private static int extinguishTarget(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return extinguish(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int extinguish(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        player.clearFire();
        context.getSource().sendSuccess(Component.text("Extinguished " + player.name() + "."), true);
        return 1;
    }

    private static int invsee(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        Optional<SyrupPlayer> maybeViewer = requirePlayer(context.getSource());
        if (maybeViewer.isEmpty()) {
            return 0;
        }
        SyrupPlayer viewer = maybeViewer.get();
        SyrupPlayer target = SyrupArguments.getPlayer(context, "player");
        if (viewer.uuid().equals(target.uuid())) {
            context.getSource().sendFailure(Component.text("You cannot view your own inventory."));
            return 0;
        }
        if (!target.isOnline() || !target.isAlive()) {
            context.getSource().sendFailure(Component.text("Cannot view inventory of " + target.name() + "."));
            return 0;
        }
        viewer.openInventoryView(target, Component.text("Inventory: " + target.name()));
        return 1;
    }

    private static Optional<SyrupPlayer> requirePlayer(SyrupCommandSource source) {
        Optional<SyrupPlayer> player = source.player();
        if (player.isEmpty()) {
            source.sendFailure(Component.text("Only a player can use this command."));
        }
        return player;
    }
}
