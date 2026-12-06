package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.nbt.SyrupList;
import net.syrupstudios.syruplibrary.api.nbt.SyrupNumber;

import java.util.ArrayList;
import java.util.List;

/** Stored definition for a server item kit. */
public record KitDefinition(
        String name,
        long cooldownSeconds,
        boolean autoGrant,
        List<SyrupCompound> items
) {
    public static final long ONE_TIME = -1L;

    /** Returns true when each player may claim this kit only once. */
    public boolean isOneTime() {
        return cooldownSeconds < 0L;
    }

    /** Returns fresh copies of all non-null items in this kit. */
    public List<SyrupCompound> copyItems() {
        List<SyrupCompound> copies = new ArrayList<>(items.size());
        for (SyrupCompound stack : items) {
            if (stack != null) {
                copies.add(stack.copy());
            }
        }
        return copies;
    }

    public static KitDefinition read(SyrupCompound tag) {
        String name = NbtFields.requireString(tag, "name");
        long cooldownSeconds = tag.get("cooldownSeconds")
                .filter(SyrupNumber.class::isInstance)
                .map(SyrupNumber.class::cast)
                .map(SyrupNumber::longValue)
                .orElse(ONE_TIME);
        boolean autoGrant = tag.contains("autoGrant") && NbtFields.readBoolean(tag, "autoGrant");
        SyrupList rawItems = tag.getList("items")
                .orElseThrow(() -> new IllegalArgumentException("Missing list: items"));
        List<SyrupCompound> items = new ArrayList<>(rawItems.size());
        for (int i = 0; i < rawItems.size(); i++) {
            if (rawItems.get(i) instanceof SyrupCompound item) {
                items.add(item.copy());
            } else {
                throw new IllegalArgumentException("Invalid item entry in kit '" + name + "'");
            }
        }
        return new KitDefinition(name, cooldownSeconds, autoGrant, List.copyOf(items));
    }

    public SyrupCompound write() {
        SyrupCompound tag = new SyrupCompound();
        tag.putString("name", name);
        tag.putLong("cooldownSeconds", cooldownSeconds);
        tag.putByte("autoGrant", NbtFields.booleanTag(autoGrant));
        SyrupList list = new SyrupList();
        for (SyrupCompound item : items) {
            if (item != null) {
                list.add(item.copy());
            }
        }
        tag.putList("items", list);
        return tag;
    }
}
