package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
//? if >=26.2 {
/*import net.minecraft.world.inventory.ContainerInput;
*///?} else {
import net.minecraft.world.inventory.ClickType;
//?}
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.syrupstudios.syruplibrary.command.SyrupCommands;

public final class AdminCommands {
    private AdminCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("invsee", SyrupCommands.Access.GAME_MASTERS,
                command -> command.then(Commands.argument("player", EntityArgument.player())
                        .executes(AdminCommands::invsee)));
        registrar.command("heal", SyrupCommands.Access.GAME_MASTERS,
                command -> command.executes(context -> heal(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> heal(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("feed", SyrupCommands.Access.GAME_MASTERS,
                command -> command.executes(context -> feed(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> feed(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("extinguish", SyrupCommands.Access.GAME_MASTERS,
                command -> command.executes(context -> extinguish(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> extinguish(context, EntityArgument.getPlayer(context, "player")))));
    }

    private static int heal(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        player.clearFire();
        context.getSource().sendSuccess(() -> Component.literal("Healed " + player.getName().getString() + "."), true);
        return 1;
    }

    private static int feed(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(20.0F);
        context.getSource().sendSuccess(() -> Component.literal("Fed " + player.getName().getString() + "."), true);
        return 1;
    }

    private static int extinguish(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        player.clearFire();
        context.getSource().sendSuccess(() -> Component.literal("Extinguished " + player.getName().getString() + "."), true);
        return 1;
    }

    private static int invsee(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer viewer = context.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (viewer == target) {
            context.getSource().sendFailure(Component.literal("You cannot view your own inventory."));
            return 0;
        }

        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                new InventoryMenu(id, inventory, new PlayerInventoryContainer(target), 5),
                Component.literal("Inventory: " + target.getName().getString())));
        return 1;
    }

    private static final class InventoryMenu extends ChestMenu {
        private InventoryMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                              PlayerInventoryContainer container, int rows) {
            super(MenuType.GENERIC_9x5, id, inventory, container, rows);
            for (int index = 5; index <= 8; index++) {
                Slot slot = slots.get(index);
                Slot blockedSlot = new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y) {
                    @Override
                    public boolean mayPickup(Player player) {
                        return false;
                    }

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return false;
                    }
                };
                blockedSlot.index = slot.index;
                slots.set(index, blockedSlot);
            }
        }

        //? if >=26.2 {
        /*@Override
        public void clicked(int slot, int button, ContainerInput clickType, Player player) {
            if (slot >= 5 && slot <= 8) {
                return;
            }
            super.clicked(slot, button, clickType, player);
        }
        *///?} else {
        @Override
        public void clicked(int slot, int button, ClickType clickType, Player player) {
            if (slot >= 5 && slot <= 8) {
                return;
            }
            super.clicked(slot, button, clickType, player);
        }
        //?}

        @Override
        public ItemStack quickMoveStack(Player player, int slot) {
            return slot >= 5 && slot <= 8 ? ItemStack.EMPTY : super.quickMoveStack(player, slot);
        }
    }

    private static final class PlayerInventoryContainer extends SimpleContainer {
        private final ServerPlayer target;

        private PlayerInventoryContainer(ServerPlayer target) {
            super(45);
            this.target = target;
        }

        @Override
        public ItemStack getItem(int slot) {
            return slotToInventory(slot) < 0
                    ? slot >= 5 && slot <= 8 ? new ItemStack(Items.BARRIER) : ItemStack.EMPTY
                    : target.getInventory().getItem(slotToInventory(slot));
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return slotToInventory(slot) < 0 || target.isRemoved()
                    ? ItemStack.EMPTY : target.getInventory().removeItem(slotToInventory(slot), amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return slotToInventory(slot) < 0 || target.isRemoved()
                    ? ItemStack.EMPTY : target.getInventory().removeItemNoUpdate(slotToInventory(slot));
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slotToInventory(slot) >= 0 && !target.isRemoved()) {
                target.getInventory().setItem(slotToInventory(slot), stack);
            }
        }

        @Override
        public void setChanged() {
            if (!target.isRemoved()) {
                target.getInventory().setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return !target.isRemoved();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slotToInventory(slot) >= 0 && !target.isRemoved();
        }

        private static int slotToInventory(int slot) {
            if (slot >= 0 && slot <= 3) {
                return 39 - slot;
            }
            if (slot == 4) {
                return 40;
            }
            return slot >= 9 && slot < 45 ? slot - 9 : -1;
        }
    }
}
