package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;

public final class InventoryCommands {
    private InventoryCommands() { }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("crafting", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().crafting().enabled(),
                command -> command.executes(context -> open(context, "crafting")));
        registrar.command("anvil", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().anvil().enabled(),
                command -> command.executes(context -> open(context, "anvil")));
        registrar.command("smithing", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().smithing().enabled(),
                command -> command.executes(context -> open(context, "smithing")));
        registrar.command("stonecutter", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().stonecutter().enabled(),
                command -> command.executes(context -> open(context, "stonecutter")));
        registrar.command("grindstone", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().grindstone().enabled(),
                command -> command.executes(context -> open(context, "grindstone")));
        registrar.command("loom", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().loom().enabled(),
                command -> command.executes(context -> open(context, "loom")));
        registrar.command("cartography", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().cartography().enabled(),
                command -> command.executes(context -> open(context, "cartography")));
        registrar.command("enderchest", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().inventory().enderchest().enabled(),
                command -> command
                        .executes(context -> openEnderChest(context, null))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> openEnderChest(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("trashcan", SyrupCommands.Access.EVERYONE,
                source -> SyrupEssentialsConfig.get().inventory().trashcan().enabled(),
                command -> command.executes(InventoryCommands::openTrashcan));
    }

    private static int open(CommandContext<CommandSourceStack> context, String type) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) return playerOnly(context);
        Component title = switch (type) {
            case "cartography" -> Component.literal("Cartography Table");
            default -> Component.literal(type.substring(0, 1).toUpperCase() + type.substring(1));
        };
        ContainerLevelAccess access = ContainerLevelAccess.create(player.level(),
                "anvil".equals(type) ? new BlockPos(player.getBlockX(), 2047, player.getBlockZ()) : player.blockPosition());
        player.openMenu(new SimpleMenuProvider((id, inventory, user) -> switch (type) {
            case "crafting" -> new VirtualCraftingMenu(id, inventory, access);
            case "anvil" -> new VirtualAnvilMenu(id, inventory, access);
            case "smithing" -> new VirtualSmithingMenu(id, inventory, access);
            case "grindstone" -> new VirtualGrindstoneMenu(id, inventory, access);
            case "loom" -> new VirtualLoomMenu(id, inventory, access);
            case "cartography" -> new VirtualCartographyTableMenu(id, inventory, access);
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
            super(MenuType.GENERIC_9x3, id, inventory, new EnderChestContainer(owner), 3);
            this.owner = owner;
        }

        @Override
        public boolean stillValid(Player player) {
            return isOwnerValid(owner);
        }
    }

    private static boolean isOwnerValid(ServerPlayer owner) {
        return !owner.isRemoved() && !owner.hasDisconnected();
    }

    private static final class EnderChestContainer implements Container {
        private final ServerPlayer owner;

        private EnderChestContainer(ServerPlayer owner) {
            this.owner = owner;
        }

        @Override
        public int getContainerSize() {
            return owner.getEnderChestInventory().getContainerSize();
        }

        @Override
        public boolean isEmpty() {
            return !isOwnerValid(owner) || owner.getEnderChestInventory().isEmpty();
        }

        @Override
        public ItemStack getItem(int slot) {
            return isOwnerValid(owner) ? owner.getEnderChestInventory().getItem(slot) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            if (!isOwnerValid(owner)) {
                return ItemStack.EMPTY;
            }
            ItemStack removed = owner.getEnderChestInventory().removeItem(slot, count);
            if (!removed.isEmpty()) {
                setChanged();
            }
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            if (!isOwnerValid(owner)) {
                return ItemStack.EMPTY;
            }
            ItemStack removed = owner.getEnderChestInventory().removeItemNoUpdate(slot);
            if (!removed.isEmpty()) {
                setChanged();
            }
            return removed;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (isOwnerValid(owner)) {
                owner.getEnderChestInventory().setItem(slot, stack);
                setChanged();
            }
        }

        @Override
        public void setChanged() {
            if (isOwnerValid(owner)) {
                owner.getEnderChestInventory().setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return isOwnerValid(owner);
        }

        @Override
        public void clearContent() {
            if (isOwnerValid(owner)) {
                owner.getEnderChestInventory().clearContent();
                setChanged();
            }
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

    private static final class VirtualGrindstoneMenu extends GrindstoneMenu {
        private VirtualGrindstoneMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }

    private static final class VirtualLoomMenu extends LoomMenu {
        private VirtualLoomMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }

    private static final class VirtualCartographyTableMenu extends CartographyTableMenu {
        private VirtualCartographyTableMenu(int id, net.minecraft.world.entity.player.Inventory inventory, ContainerLevelAccess access) {
            super(id, inventory, access);
        }
        @Override public boolean stillValid(Player player) { return true; }
    }
}
