package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class WorldData {
    private Warps warps;
    private String levelName;
    private final Map<String, SyrupLocation> pendingTeleports;
    private final Map<String, MuteEntry> mutes;
    /** The whole file root that this data was read from. Null for data that has not been read from a file. */
    private final SyrupCompound source;
    private boolean update = false;

    public WorldData(String levelName) {
        this(new Warps(), levelName, Map.of(), Map.of(), null);
    }

    private WorldData(
            Warps warps,
            String levelName,
            Map<String, SyrupLocation> pendingTeleports,
            Map<String, MuteEntry> mutes,
            SyrupCompound source
    ) {
        this.warps = warps;
        this.levelName = levelName;
        this.pendingTeleports = new HashMap<>(pendingTeleports);
        this.mutes = new HashMap<>(mutes);
        this.source = source;
    }

    /**
     * Reads a world save file root.
     *
     * @throws IllegalArgumentException if a required field is missing or has the wrong type
     */
    public static WorldData read(SyrupCompound root) {
        SyrupCompound world = NbtFields.requireCompound(root, "worldData");
        Warps warps = new Warps(NbtFields.readDestinations(NbtFields.requireCompound(world, "warps")));
        String levelName = NbtFields.requireString(world, "levelName");
        Map<String, SyrupLocation> pendingTeleports = new HashMap<>();
        if (world.contains("pendingTeleports")) {
            SyrupCompound pendingTag = NbtFields.requireCompound(world, "pendingTeleports");
            for (String key : pendingTag.keys()) {
                SyrupCompound entryTag = pendingTag.getCompound(key)
                        .orElseThrow(() -> new IllegalArgumentException("Invalid pending teleport entry: " + key));
                pendingTeleports.put(key, NbtFields.readLocation(entryTag));
            }
        }
        Map<String, MuteEntry> mutes = new HashMap<>();
        if (world.contains("mutes")) {
            SyrupCompound mutesTag = NbtFields.requireCompound(world, "mutes");
            for (String key : mutesTag.keys()) {
                SyrupCompound entryTag = mutesTag.getCompound(key)
                        .orElseThrow(() -> new IllegalArgumentException("Invalid mute entry: " + key));
                mutes.put(key, MuteEntry.read(entryTag));
            }
        }
        return new WorldData(warps, levelName, pendingTeleports, mutes, root);
    }

    /**
     * Writes the current values into the retained file root and returns it, keeping unknown fields.
     */
    public SyrupCompound toCompound() {
        SyrupCompound root = source != null ? source : new SyrupCompound();
        SyrupCompound world = root.getCompound("worldData").orElseGet(SyrupCompound::new);
        SyrupCompound warpsTag = world.getCompound("warps").orElseGet(SyrupCompound::new);
        NbtFields.writeDestinations(warpsTag, warps.getDestinations());
        world.putCompound("warps", warpsTag);
        world.putString("levelName", levelName);
        SyrupCompound existingPending = world.getCompound("pendingTeleports").orElseGet(SyrupCompound::new);
        SyrupCompound writtenPending = new SyrupCompound();
        for (Map.Entry<String, SyrupLocation> entry : pendingTeleports.entrySet()) {
            SyrupCompound entryTag = existingPending.getCompound(entry.getKey()).orElseGet(SyrupCompound::new);
            NbtFields.writeLocation(entryTag, entry.getValue());
            writtenPending.put(entry.getKey(), entryTag);
        }
        world.putCompound("pendingTeleports", writtenPending);
        SyrupCompound existingMutes = world.getCompound("mutes").orElseGet(SyrupCompound::new);
        SyrupCompound writtenMutes = new SyrupCompound();
        for (Map.Entry<String, MuteEntry> entry : mutes.entrySet()) {
            SyrupCompound entryTag = existingMutes.getCompound(entry.getKey()).orElseGet(SyrupCompound::new);
            writtenMutes.put(entry.getKey(), entry.getValue().toCompound(entryTag));
        }
        world.putCompound("mutes", writtenMutes);
        root.putCompound("worldData", world);
        return root;
    }

    public Warps getWarps() {
        return warps;
    }

    public String getLevelName() {
        return levelName;
    }

    public boolean isUpdate() {
        return update;
    }

    public void triggerUpdate() {
        this.update = true;
    }

    public void clearUpdate() {
        this.update = false;
        this.warps.clearUpdate();
    }

    public void createWarp(String name, SyrupLocation location) {
        this.warps.addLocation(name, location);
        triggerUpdate();
    }

    public void deleteWarp(String name) {
        this.warps.removeLocation(name);
        triggerUpdate();
    }

    public void setPendingTeleport(UUID playerId, SyrupLocation target) {
        pendingTeleports.put(playerId.toString(), target);
        triggerUpdate();
    }

    public Optional<SyrupLocation> getPendingTeleport(UUID playerId) {
        return Optional.ofNullable(pendingTeleports.get(playerId.toString()));
    }

    public void clearPendingTeleport(UUID playerId) {
        if (pendingTeleports.remove(playerId.toString()) != null) {
            triggerUpdate();
        }
    }

    public void setMute(UUID playerId, MuteEntry entry) {
        mutes.put(playerId.toString(), entry);
        triggerUpdate();
    }

    public Optional<MuteEntry> getMute(UUID playerId) {
        return Optional.ofNullable(mutes.get(playerId.toString()));
    }

    public void clearMute(UUID playerId) {
        if (mutes.remove(playerId.toString()) != null) {
            triggerUpdate();
        }
    }

    public Map<String, MuteEntry> getMutesSnapshot() {
        return Map.copyOf(mutes);
    }
}
