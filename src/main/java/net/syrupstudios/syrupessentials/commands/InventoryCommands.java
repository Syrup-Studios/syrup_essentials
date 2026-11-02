package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.core.BlockPos;
import net.syrupstudios.syruplibrary.command.SyrupCommands;

public final class InventoryCommands {
    private InventoryCommands() { }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("open", SyrupCommands.Access.GAME_MASTERS, command -> {
            for (String type : new String[]{"crafting", "anvil", "smithing", "stonecutter"}) {
                command.then(Commands.literal(type).executes(context -> open(context, type)));
            }
        });
        registrar.command("enderchest", SyrupCommands.Access.GAME_MASTERS, command -> command
                .executes(context -> openEnderChest(context, null))
                .then(Commands.argument("player", EntityArgument.player())
                        .executes(context -> openEnderChest(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("trashcan", SyrupCommands.Access.EVERYONE,
                command -> command.executes(InventoryCommands::openTrashcan));
    }

    private static int open(CommandContext<CommandSourceStack> context, String type) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) return playerOnly(context);
        Component title = Component.literal(type.substring(0, 1).toUpperCase() + type.substring(1));
        ContainerLevelAccess access = ContainerLevelAccess.create(player.level(),
                new BlockPos(0, Integer.MAX_VALUE, 0));
        player.openMenu(new SimpleMenuProvider((id, inventory, user) -> switch (type) {
            case "crafting" -> new VirtualCraftingMenu(id, inventory, access);
            case "anvil" -> new VirtualAnvilMenu(id, inventory, access);
            case "smithing" -> new VirtualSmithingMenu(id, inventory, access);
            default -> new VirtualStonecutterMenu(id, inventory, access);
        }, title));
        return 1;
    }

    private static int openEnderChest(CommandContext<CommandSourceStack> context, ServerPlayer target) {
        ServerPlayer viewer = context.getSource().getPlayer();
        if (viewer == null) return playerOnly(context);
        if (target == null) target = viewer;
        ServerPlayer owner = target;
        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                new EnderChestMenu(id, inventory, owner),
                Component.literal("Ender Chest: " + owner.getName().getString())));
        return 1;
    }

    private static int openTrashcan(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) return playerOnly(context);
        SimpleContainer container = new SimpleContainer(27);
        player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                new TrashMenu(id, inventory, container), Component.literal("Trash")));
        return 1;
    }

    private static int playerOnly(CommandContext<CommandSourceStack> context) {
        context.getSource().sendFailure(Component.literal("Only a player can use this command."));
        return 0;
    }

    private static final class TrashMenu extends ChestMenu {
        private final SimpleContainer container;
        private TrashMenu(int id, net.minecraft.world.entity.player.Inventory inventory, SimpleContainer container) {
            super(MenuType.GENERIC_9x3, id, inventory, container, 3);
            this.container = container;
        }

        @Override
        public void removed(Player player) {
            super.removed(player);
            container.clearContent();
        }
    }

    private static final class EnderChestMenu extends ChestMenu {
        private final ServerPlayer owner;
        private EnderChestMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ServerPlayer owner) {
            super(MenuType.GENERIC_9x3, id, inventory, owner.getEnderChestInventory(), 3);
            this.owner = owner;
        }

        @Override
        public boolean stillValid(Player player) {
            return !owner.isRemoved();
        }
    }

    private static final class VirtualCraftingMenu extends CraftingMenu {
        private VirtualCraftingMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }

    private static final class VirtualAnvilMenu extends AnvilMenu {
        private VirtualAnvilMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }

    private static final class VirtualSmithingMenu extends SmithingMenu {
        private VirtualSmithingMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }

    private static final class VirtualStonecutterMenu extends StonecutterMenu {
        private VirtualStonecutterMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }
}
