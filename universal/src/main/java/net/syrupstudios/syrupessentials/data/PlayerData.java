package net.syrupstudios.syrupessentials.data;

import net.syrupstudios.syruplibrary.api.nbt.SyrupCompound;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;

import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PlayerData {
    private final UUID playerId;
    private final String playerName;
    private SyrupLocation lastLocation;
    private Homes homes;
    private final LinkedList<SyrupLocation> locationHistory = new LinkedList<>();
    private boolean update;
    private boolean muted;
    private boolean canFly;
    private boolean godmode;
    private String nickname;
    /** The whole file root that this data was read from. Null for data that has not been read from a file. */
    private final SyrupCompound source;

    public PlayerData(UUID playerId, String playerName) {
        this(playerId, playerName, new Homes(), null, false, false, false, "", null);
    }

    private PlayerData(
            UUID playerId,
            String playerName,
            Homes homes,
            SyrupLocation lastLocation,
            boolean muted,
            boolean canFly,
            boolean godmode,
            String nickname,
            SyrupCompound source
    ) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.homes = homes;
        this.lastLocation = lastLocation;
        this.muted = muted;
        this.canFly = canFly;
        this.godmode = godmode;
        this.nickname = nickname;
        this.source = source;
    }

    /**
     * Reads a player save file root. The root is kept, so {@link #toCompound()} can write back
     * fields that this class does not use.
     *
     * @throws IllegalArgumentException if a required field is missing or has the wrong type
     */
    public static PlayerData read(SyrupCompound root) {
        SyrupCompound data = NbtFields.requireCompound(root, "playerData");
        UUID playerId = data.getUuid("playerId")
                .orElseThrow(() -> new IllegalArgumentException("Missing playerId"));
        String playerName = NbtFields.requireString(data, "playerName");
        Homes homes = new Homes(NbtFields.readDestinations(NbtFields.requireCompound(data, "homes")));
        boolean muted = NbtFields.readBoolean(data, "isMuted");
        boolean canFly = NbtFields.readBoolean(data, "canFly");
        boolean godmode = NbtFields.readBoolean(data, "godmode");
        String nickname = NbtFields.requireString(data, "nickname");
        SyrupLocation lastLocation = data.contains("lastLocation")
                ? NbtFields.readLocation(NbtFields.requireCompound(data, "lastLocation"))
                : null;
        return new PlayerData(playerId, playerName, homes, lastLocation, muted, canFly, godmode, nickname, root);
    }

    /**
     * Writes the current values into the retained file root and returns it. Fields outside this
     * class are not changed.
     */
    public SyrupCompound toCompound() {
        return toCompound(source);
    }

    public SyrupCompound toCompound(SyrupCompound base) {
        SyrupCompound root = base != null ? base : new SyrupCompound();
        SyrupCompound data = root.getCompound("playerData").orElseGet(SyrupCompound::new);
        data.putUuid("playerId", playerId);
        data.putString("playerName", playerName);
        SyrupCompound homesTag = data.getCompound("homes").orElseGet(SyrupCompound::new);
        NbtFields.writeDestinations(homesTag, homes.getDestinations());
        data.putCompound("homes", homesTag);
        data.putByte("canFly", NbtFields.booleanTag(canFly));
        data.putByte("godmode", NbtFields.booleanTag(godmode));
        data.putByte("isMuted", NbtFields.booleanTag(muted));
        data.putString("nickname", nickname == null ? "" : nickname);
        if (lastLocation == null) {
            data.remove("lastLocation");
        } else {
            SyrupCompound last = data.getCompound("lastLocation").orElseGet(SyrupCompound::new);
            NbtFields.writeLocation(last, lastLocation);
            data.putCompound("lastLocation", last);
        }
        root.putCompound("playerData", data);
        return root;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public SyrupLocation getLastLocation() {
        return lastLocation;
    }

    public Homes getHomes() {
        return homes;
    }

    public boolean isMuted() {
        return muted;
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public boolean isCanFly() {
        return canFly;
    }

    public void setCanFly(boolean canFly) {
        this.canFly = canFly;
    }

    public boolean isGodmode() {
        return godmode;
    }

    public void setGodmode(boolean godmode) {
        this.godmode = godmode;
    }

    public String getNickname() {
        return nickname;
    }

    public boolean isUpdate() {
        return update;
    }

    public void triggerUpdate() {
        this.update = true;
    }

    public void clearUpdate() {
        this.update = false;
        this.homes.clearUpdate();
    }

    public boolean checkForHomeUpdates() {
        return homes.requiresUpdate();
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
        triggerUpdate();
    }

    /** Updates the cached mute flag and marks player data dirty when changed. */
    public void updateMuted(boolean muted) {
        if (this.muted != muted) {
            this.muted = muted;
            triggerUpdate();
        }
    }

    /** Records the latest saved position for offline teleport and marks data dirty. */
    public void updateLastLocation(SyrupLocation location) {
        this.lastLocation = location;
        triggerUpdate();
    }

    public void addHome(String name, SyrupLocation location) {
        this.homes.addLocation(name, location);
        triggerUpdate();
    }

    public void removeHome(String name) {
        this.homes.removeLocation(name);
        triggerUpdate();
    }

    /**
     * Adds a location to the in-memory history and trims it to {@code maximum} entries. The
     * history is not saved. The caller checks the back settings before it calls this.
     */
    public void addTeleportHistory(SyrupLocation location, int maximum) {
        locationHistory.add(location);
        trimTeleportHistory(maximum);
    }

    public List<SyrupLocation> copyTeleportHistory() {
        return new LinkedList<>(locationHistory);
    }

    public void restoreTeleportHistory(List<SyrupLocation> history) {
        locationHistory.clear();
        locationHistory.addAll(history);
    }

    /** Adds a death location to the history. The caller applies the back settings. */
    public void addDeathLocation(SyrupLocation location, int maximum) {
        addTeleportHistory(location, maximum);
    }

    public Optional<SyrupLocation> peekLocationHistory(int maximum) {
        trimTeleportHistory(maximum);
        if (!locationHistory.isEmpty()) {
            return Optional.of(locationHistory.getLast());
        }
        return Optional.empty();
    }

    public Optional<SyrupLocation> popLocationHistory(int maximum) {
        trimTeleportHistory(maximum);
        if (!locationHistory.isEmpty()) {
            return Optional.of(locationHistory.removeLast());
        }
        return Optional.empty();
    }

    private void trimTeleportHistory(int maximum) {
        while (locationHistory.size() > maximum) {
            locationHistory.removeFirst();
        }
    }
}
