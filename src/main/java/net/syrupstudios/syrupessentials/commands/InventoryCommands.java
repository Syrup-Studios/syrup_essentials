package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.inventory.SyrupWorkstation;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;

import java.util.Optional;

public final class InventoryCommands {
    private InventoryCommands() {
    }

    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("crafting", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().crafting().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.CRAFTING, "Crafting")));
        registrar.command("anvil", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().anvil().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.ANVIL, "Anvil")));
        registrar.command("smithing", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().smithing().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.SMITHING, "Smithing")));
        registrar.command("stonecutter", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().stonecutter().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.STONECUTTER, "Stonecutter")));
        registrar.command("grindstone", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().grindstone().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.GRINDSTONE, "Grindstone")));
        registrar.command("loom", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().loom().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.LOOM, "Loom")));
        registrar.command("cartography", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().cartography().enabled(),
                command -> command.executes(context -> openWorkstation(context, SyrupWorkstation.CARTOGRAPHY, "Cartography Table")));
        registrar.command("enderchest", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().enderchest().enabled(),
                command -> command
                        .executes(context -> openEnderChest(context, null))
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(context -> openEnderChest(context, SyrupArguments.getPlayer(context, "player")))));
        registrar.command("trashcan", SyrupCommandRegistrar.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().inventory().trashcan().enabled(),
                command -> command.executes(InventoryCommands::openTrashcan));
    }

    private static int openWorkstation(
            CommandContext<SyrupCommandSource> context,
            SyrupWorkstation workstation,
            String title
    ) {
        Optional<SyrupPlayer> player = context.getSource().player();
        if (player.isEmpty()) {
            return playerOnly(context);
        }
        player.get().openWorkstation(workstation, Component.text(title));
        return 1;
    }

    private static int openEnderChest(CommandContext<SyrupCommandSource> context, SyrupPlayer target) {
        Optional<SyrupPlayer> viewer = context.getSource().player();
        if (viewer.isEmpty()) {
            return playerOnly(context);
        }
        SyrupPlayer owner = target != null ? target : viewer.get();
        viewer.get().openEnderChest(owner, Component.text("Ender Chest: " + owner.name()));
        return 1;
    }

    private static int openTrashcan(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = context.getSource().player();
        if (player.isEmpty()) {
            return playerOnly(context);
        }
        player.get().openTrashcan(Component.text("Trash"));
        return 1;
    }

    private static int playerOnly(CommandContext<SyrupCommandSource> context) {
        context.getSource().sendFailure(Component.text("Only a player can use this command."));
        return 0;
    }
}
