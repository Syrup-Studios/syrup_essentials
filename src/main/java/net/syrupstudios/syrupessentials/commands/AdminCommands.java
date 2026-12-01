package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
//? if <1.21.1 {
import net.minecraft.world.entity.LivingEntity;
//?}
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
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;

public final class AdminCommands {
    private static final int CONTAINER_SIZE = 45;
    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private AdminCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("invsee", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().invsee().enabled(),
                command -> command.then(Commands.argument("player", EntityArgument.player())
                        .executes(AdminCommands::invsee)));
        registrar.command("heal", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().heal().enabled(),
                command -> command.executes(context -> heal(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> heal(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("feed", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().feed().enabled(),
                command -> command.executes(context -> feed(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> feed(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("extinguish", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().admin().extinguish().enabled(),
                command -> command.executes(context -> extinguish(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> extinguish(context, EntityArgument.getPlayer(context, "player")))));
    }

    private static int heal(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        if (!player.isAlive()) {
            context.getSource().sendFailure(Component.literal("Cannot heal a dead player."));
            return 0;
        }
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
        if (!isTargetValid(target)) {
            context.getSource().sendFailure(Component.literal("Cannot view inventory of " + target.getName().getString() + "."));
            return 0;
        }

        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) ->
                new InventoryMenu(id, inventory, new PlayerInventoryContainer(target), target, 5),
                Component.literal("Inventory: " + target.getName().getString())));
        return 1;
    }

    private static boolean isTargetValid(ServerPlayer target) {
        return !target.isRemoved() && target.isAlive() && !target.hasDisconnected();
    }

    private static boolean canEquip(ServerPlayer target, ItemStack stack, EquipmentSlot equipmentSlot) {
        //? if >=1.21.11 {
        /*return target.isEquippableInSlot(stack, equipmentSlot);
        *///?} else if >=1.21.1 {
        /*return target.getEquipmentSlotForItem(stack) == equipmentSlot;
        *///?} else {
        return LivingEntity.getEquipmentSlotForItem(stack) == equipmentSlot;
        //?}
    }

    private static final class InventoryMenu extends ChestMenu {
        private InventoryMenu(int id, net.minecraft.world.entity.player.Inventory inventory,
                              PlayerInventoryContainer container, ServerPlayer target, int rows) {
            super(MenuType.GENERIC_9x5, id, inventory, container, rows);
            for (int index = 0; index < ARMOR_SLOTS.length; index++) {
                Slot slot = slots.get(index);
                EquipmentSlot equipmentSlot = ARMOR_SLOTS[index];
                Slot armorSlot = new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y) {
                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return isTargetValid(target) && canEquip(target, stack, equipmentSlot);
                    }
                };
                armorSlot.index = slot.index;
                slots.set(index, armorSlot);
            }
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

                    @Override
                    public int getMaxStackSize() {
                        return 0;
                    }

                    @Override
                    public int getMaxStackSize(ItemStack stack) {
                        return 0;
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
        public boolean canDragTo(Slot slot) {
            return !(slot.index >= 5 && slot.index <= 8) && super.canDragTo(slot);
        }

        @Override
        public boolean canTakeItemForPickAll(ItemStack carried, Slot targetSlot) {
            return !(targetSlot.index >= 5 && targetSlot.index <= 8) && super.canTakeItemForPickAll(carried, targetSlot);
        }

        @Override
        public ItemStack quickMoveStack(Player player, int slotIndex) {
            if (slotIndex >= 5 && slotIndex <= 8) {
                return ItemStack.EMPTY;
            }
            Slot slot = slots.get(slotIndex);
            if (slot == null || !slot.hasItem()) {
                return ItemStack.EMPTY;
            }
            ItemStack stack = slot.getItem();
            ItemStack copied = stack.copy();
            if (slotIndex < CONTAINER_SIZE) {
                if (!moveItemStackTo(stack, CONTAINER_SIZE, slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 9, CONTAINER_SIZE, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            return copied;
        }
    }

    private static final class PlayerInventoryContainer implements Container {
        private final ServerPlayer target;

        private PlayerInventoryContainer(ServerPlayer target) {
            this.target = target;
        }

        @Override
        public int getContainerSize() {
            return CONTAINER_SIZE;
        }

        @Override
        public boolean isEmpty() {
            if (!isTargetValid(target)) {
                return true;
            }
            for (int slot = 0; slot < CONTAINER_SIZE; slot++) {
                int invSlot = slotToInventory(slot);
                if (invSlot >= 0 && !target.getInventory().getItem(invSlot).isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            if (slot >= 5 && slot <= 8) {
                return new ItemStack(Items.BARRIER);
            }
            int invSlot = slotToInventory(slot);
            if (invSlot < 0 || !isTargetValid(target)) {
                return ItemStack.EMPTY;
            }
            return target.getInventory().getItem(invSlot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            int invSlot = slotToInventory(slot);
            if (invSlot < 0 || !isTargetValid(target)) {
                return ItemStack.EMPTY;
            }
            ItemStack removed = target.getInventory().removeItem(invSlot, amount);
            if (!removed.isEmpty()) {
                setChanged();
            }
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            int invSlot = slotToInventory(slot);
            if (invSlot < 0 || !isTargetValid(target)) {
                return ItemStack.EMPTY;
            }
            ItemStack removed = target.getInventory().removeItemNoUpdate(invSlot);
            if (!removed.isEmpty()) {
                setChanged();
            }
            return removed;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            int invSlot = slotToInventory(slot);
            if (invSlot >= 0 && isTargetValid(target)) {
                target.getInventory().setItem(invSlot, stack);
                setChanged();
            }
        }

        @Override
        public void setChanged() {
            if (isTargetValid(target)) {
                target.getInventory().setChanged();
                target.inventoryMenu.broadcastChanges();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return isTargetValid(target);
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            int invSlot = slotToInventory(slot);
            if (invSlot < 0 || !isTargetValid(target)) {
                return false;
            }
            if (slot < ARMOR_SLOTS.length) {
                return canEquip(target, stack, ARMOR_SLOTS[slot]);
            }
            return true;
        }

        @Override
        public void clearContent() {
        }

        private static int slotToInventory(int slot) {
            if (slot >= 0 && slot <= 3) {
                return 39 - slot;
            }
            if (slot == 4) {
                return 40;
            }
            return slot >= 9 && slot < CONTAINER_SIZE ? slot - 9 : -1;
        }
    }
}
