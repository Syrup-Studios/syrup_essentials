package net.syrupstudios.syrupessentials.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Stored definition for a server item kit. */
public record KitDefinition(
        String name,
        long cooldownSeconds,
        boolean autoGrant,
        List<ItemStack> items
) {
    public static final long ONE_TIME = -1L;

    public static final Codec<KitDefinition> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Codec.STRING.fieldOf("name").forGetter(KitDefinition::name),
            Codec.LONG.optionalFieldOf("cooldownSeconds", ONE_TIME).forGetter(KitDefinition::cooldownSeconds),
            Codec.BOOL.optionalFieldOf("autoGrant", false).forGetter(KitDefinition::autoGrant),
            ItemStack.CODEC.listOf().fieldOf("items").forGetter(KitDefinition::items)
    ).apply(builder, KitDefinition::new));

    /** Returns true when each player may claim this kit only once. */
    public boolean isOneTime() {
        return cooldownSeconds < 0L;
    }

    /** Returns fresh copies of all non-empty items in this kit. */
    public List<ItemStack> copyItems() {
        List<ItemStack> copies = new ArrayList<>(items.size());
        for (ItemStack stack : items) {
            if (stack != null && !stack.isEmpty()) {
                copies.add(stack.copy());
            }
        }
        return copies;
    }
}
