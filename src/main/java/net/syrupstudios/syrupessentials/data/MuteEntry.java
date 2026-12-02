package net.syrupstudios.syrupessentials.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Stored mute record for an online or offline player. */
public record MuteEntry(
        String playerName,
        long mutedAtEpochMs,
        long expiresAtEpochMs,
        String reason,
        String mutedBy
) {
    public static final long PERMANENT = -1L;

    public static final Codec<MuteEntry> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Codec.STRING.fieldOf("playerName").forGetter(MuteEntry::playerName),
            Codec.LONG.optionalFieldOf("mutedAt", 0L).forGetter(MuteEntry::mutedAtEpochMs),
            Codec.LONG.optionalFieldOf("expiresAt", PERMANENT).forGetter(MuteEntry::expiresAtEpochMs),
            Codec.STRING.optionalFieldOf("reason", "").forGetter(MuteEntry::reason),
            Codec.STRING.optionalFieldOf("mutedBy", "").forGetter(MuteEntry::mutedBy)
    ).apply(builder, MuteEntry::new));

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
}
