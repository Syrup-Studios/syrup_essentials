package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.nbt.SyrupList;
import net.syrupstudios.syruplibrary.api.nbt.SyrupNumber;
import net.syrupstudios.syruplibrary.api.nbt.SyrupTag;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Typed reads and writes for the save file fields. Writes replace only the fields they own, so
 * every other tag in the same compound keeps its value and type.
 */
final class NbtFields {
    private NbtFields() {
    }

    static SyrupCompound requireCompound(SyrupCompound parent, String key) {
        return parent.getCompound(key).orElseThrow(() -> new IllegalArgumentException("Missing compound: " + key));
    }

    static String requireString(SyrupCompound parent, String key) {
        return parent.getString(key).orElseThrow(() -> new IllegalArgumentException("Missing string: " + key));
    }

    static SyrupNumber requireNumber(SyrupCompound parent, String key) {
        SyrupTag tag = parent.get(key).orElseThrow(() -> new IllegalArgumentException("Missing field: " + key));
        if (tag instanceof SyrupNumber number) {
            return number;
        }
        throw new IllegalArgumentException("Field is not a number: " + key);
    }

    /** Reads a boolean stored as a numeric tag. Any non-zero value is true. */
    static boolean readBoolean(SyrupCompound parent, String key) {
        return requireNumber(parent, key).doubleValue() != 0.0;
    }

    static byte booleanTag(boolean value) {
        return (byte) (value ? 1 : 0);
    }

    static SyrupLocation readLocation(SyrupCompound entry) {
        String dimension = requireString(entry, "dim");
        SyrupList pos = entry.getList("pos").orElseThrow(() -> new IllegalArgumentException("Missing list: pos"));
        if (pos.size() != 3) {
            throw new IllegalArgumentException("Position needs 3 numbers");
        }
        double x = positionNumber(pos, 0);
        double y = positionNumber(pos, 1);
        double z = positionNumber(pos, 2);
        float yaw = (float) requireNumber(entry, "yaw").doubleValue();
        float pitch = (float) requireNumber(entry, "pitch").doubleValue();
        return new SyrupLocation(dimension, x, y, z, yaw, pitch);
    }

    private static double positionNumber(SyrupList pos, int index) {
        if (pos.get(index) instanceof SyrupNumber number) {
            return number.doubleValue();
        }
        throw new IllegalArgumentException("Position needs 3 numbers");
    }

    /** Writes the location fields into an existing location entry and keeps any other fields in it. */
    static void writeLocation(SyrupCompound entry, SyrupLocation location) {
        entry.putString("dim", location.dimension());
        SyrupList pos = new SyrupList();
        pos.add(SyrupNumber.ofDouble(location.x()));
        pos.add(SyrupNumber.ofDouble(location.y()));
        pos.add(SyrupNumber.ofDouble(location.z()));
        entry.putList("pos", pos);
        entry.putFloat("yaw", location.yaw());
        entry.putFloat("pitch", location.pitch());
    }

    /** Reads the {@code destinations} compound of a holder. Any invalid entry fails the whole read. */
    static Map<String, SyrupLocation> readDestinations(SyrupCompound holder) {
        SyrupCompound destinations = requireCompound(holder, "destinations");
        Map<String, SyrupLocation> result = new LinkedHashMap<>();
        for (String key : destinations.keys()) {
            SyrupCompound entry = destinations.getCompound(key)
                    .orElseThrow(() -> new IllegalArgumentException("Invalid location entry: " + key));
            result.put(key, readLocation(entry));
        }
        return result;
    }

    /**
     * Writes the {@code destinations} compound of a holder. Entries that still exist keep their
     * original compound, so unknown fields inside an entry are kept.
     */
    static void writeDestinations(SyrupCompound holder, Map<String, SyrupLocation> destinations) {
        SyrupCompound existing = holder.getCompound("destinations").orElseGet(SyrupCompound::new);
        SyrupCompound written = new SyrupCompound();
        for (Map.Entry<String, SyrupLocation> destination : destinations.entrySet()) {
            SyrupCompound entry = existing.getCompound(destination.getKey()).orElseGet(SyrupCompound::new);
            writeLocation(entry, destination.getValue());
            written.put(destination.getKey(), entry);
        }
        holder.putCompound("destinations", written);
    }
}
