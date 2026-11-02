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
import net.minecraft.world.item.ItemStack;
import net.syrupstudios.syruplibrary.command.SyrupCommands;

public final class AdminCommands {
    private AdminCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("invsee", SyrupCommands.Access.GAME_MASTERS,
                command -> command.then(Commands.argument("player", EntityArgument.player())
                        .executes(AdminCommands::invsee)));
    }

    private static int invsee(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer viewer = context.getSource().getPlayerOrException();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");
        if (viewer == target) {
            context.getSource().sendFailure(Component.literal("You cannot view your own inventory."));
            return 0;
        }

        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                new ChestMenu(MenuType.GENERIC_9x5, id, inventory, new PlayerInventoryContainer(target), 5),
                Component.literal("Inventory: " + target.getName().getString())));
        return 1;
    }

    private static final class PlayerInventoryContainer extends SimpleContainer {
        private final ServerPlayer target;

        private PlayerInventoryContainer(ServerPlayer target) {
            super(45);
            this.target = target;
        }

        @Override
        public ItemStack getItem(int slot) {
            return slotToInventory(slot) < 0 ? ItemStack.EMPTY : target.getInventory().getItem(slotToInventory(slot));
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
