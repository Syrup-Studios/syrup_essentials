package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.nbt.SyrupNumber;
import net.syrupstudios.syruplibrary.api.nbt.SyrupTag;

/** Stored mute record for an online or offline player. */
public record MuteEntry(
        String playerName,
        long mutedAtEpochMs,
        long expiresAtEpochMs,
        String reason,
        String mutedBy
) {
    public static final long PERMANENT = -1L;

    /** Reads a mute entry from its SNBT compound. */
    public static MuteEntry read(SyrupCompound compound) {
        String playerName = NbtFields.requireString(compound, "playerName");
        long mutedAt = readOptionalLong(compound, "mutedAt", 0L);
        long expiresAt = readOptionalLong(compound, "expiresAt", PERMANENT);
        String reason = readOptionalString(compound, "reason", "");
        String mutedBy = readOptionalString(compound, "mutedBy", "");
        return new MuteEntry(playerName, mutedAt, expiresAt, reason, mutedBy);
    }

    /** Writes this entry into {@code existing} (preserving unknown fields) and returns it. */
    public SyrupCompound toCompound(SyrupCompound existing) {
        SyrupCompound tag = existing != null ? existing : new SyrupCompound();
        tag.putString("playerName", playerName);
        tag.putLong("mutedAt", mutedAtEpochMs);
        tag.putLong("expiresAt", expiresAtEpochMs);
        tag.putString("reason", reason == null ? "" : reason);
        tag.putString("mutedBy", mutedBy == null ? "" : mutedBy);
        return tag;
    }

    /** Returns true when this mute has no expiration timestamp. */
    public boolean isPermanent() {
        return expiresAtEpochMs <= 0L;
    }

    /** Returns true when this timed mute has reached or passed {@code nowEpochMs}. */
    public boolean isExpired(long nowEpochMs) {
        return !isPermanent() && nowEpochMs >= expiresAtEpochMs;
    }

    /** Returns remaining milliseconds until expiry, or {@link #PERMANENT} for permanent mutes. */
    public long remainingMillis(long nowEpochMs) {
        return isPermanent() ? PERMANENT : Math.max(0L, expiresAtEpochMs - nowEpochMs);
    }

    private static long readOptionalLong(SyrupCompound compound, String key, long defaultValue) {
        if (!compound.contains(key)) {
            return defaultValue;
        }
        SyrupTag tag = compound.get(key).orElse(null);
        if (tag instanceof SyrupNumber number) {
            return number.longValue();
        }
        throw new IllegalArgumentException("Field is not a number: " + key);
    }

    private static String readOptionalString(SyrupCompound compound, String key, String defaultValue) {
        if (!compound.contains(key)) {
            return defaultValue;
        }
        return NbtFields.requireString(compound, key);
    }
}
