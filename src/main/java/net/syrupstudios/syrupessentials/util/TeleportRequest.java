package net.syrupstudios.syrupessentials.util;

import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;

import java.util.UUID;

public class TeleportRequest {
    private final UUID receiverPlayerUUID;
    private final SyrupPlayer senderPlayer;
    private final long expiresAtTick;
    private final TeleportRequestType teleportRequestType;

    public TeleportRequest(
            UUID receiverPlayerUUID,
            SyrupPlayer senderPlayer,
            long expiresAtTick,
            boolean isTpaHere
    ) {
        this.receiverPlayerUUID = receiverPlayerUUID;
        this.senderPlayer = senderPlayer;
        this.expiresAtTick = expiresAtTick;
        this.teleportRequestType = isTpaHere ? TeleportRequestType.TPAHERE : TeleportRequestType.TPA;
    }

    public UUID getReceiverPlayerUUID() {
        return receiverPlayerUUID;
    }

    public SyrupPlayer getSenderPlayer() {
        return senderPlayer;
    }

    public long getExpiresAtTick() {
        return expiresAtTick;
    }

    public TeleportRequestType getTeleportRequestType() {
        return teleportRequestType;
    }

    public boolean isTpaHere() {
        return teleportRequestType.equals(TeleportRequestType.TPAHERE);
    }
}

enum TeleportRequestType {
    TPA,       // sender teleports to receiver
    TPAHERE    // receiver teleports to sender
}
