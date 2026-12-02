package net.syrupstudios.syrupessentials.data;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.Data;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.syrupstudios.syruplibrary.teleport.SyrupTeleports;
import net.syrupstudios.syruplibrary.teleport.TeleportTarget;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Data
public class WorldData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private Warps warps;
    private String levelName;
    private Map<String, TeleportTarget> pendingTeleports;
    private Map<String, MuteEntry> mutes;
    private boolean update = false;

    public WorldData(String levelName){
        this.warps = new Warps();
        this.levelName = levelName;
        this.pendingTeleports = new HashMap<>();
        this.mutes = new HashMap<>();
    }

    public WorldData(Warps warps, String levelName){
        this(warps, levelName, Map.of(), Map.of());
    }

    public WorldData(Warps warps, String levelName, Map<String, TeleportTarget> pendingTeleports){
        this(warps, levelName, pendingTeleports, Map.of());
    }

    public WorldData(Warps warps, String levelName, Map<String, TeleportTarget> pendingTeleports, Map<String, MuteEntry> mutes){
        this.warps = warps;
        this.levelName = levelName;
        this.pendingTeleports = new HashMap<>(pendingTeleports);
        this.mutes = new HashMap<>(mutes);
    }

    public void triggerUpdate(){
        this.update = true;
    }

    public void clearUpdate(){
        this.update = false;
        this.warps.clearUpdate();
    }

    public static final Codec<WorldData> CODEC = RecordCodecBuilder.create(builder -> builder.group(
            Warps.CODEC.fieldOf("warps").forGetter(worldData -> worldData.warps),
            Codec.STRING.fieldOf("levelName").forGetter(worldData -> worldData.levelName),
            Codec.unboundedMap(Codec.STRING, TeleportTarget.CODEC)
                    .optionalFieldOf("pendingTeleports", Map.of())
                    .forGetter(worldData -> worldData.pendingTeleports),
            Codec.unboundedMap(Codec.STRING, MuteEntry.CODEC)
                    .optionalFieldOf("mutes", Map.of())
                    .forGetter(worldData -> worldData.mutes)
        ).apply(builder, WorldData::new));

    public void readNbt(CompoundTag tag){
        Optional<WorldData> worldData = CODEC.parse(NbtOps.INSTANCE, tag.get("worldData"))
                .resultOrPartial(LOGGER::error);

        worldData.ifPresent(data -> {
            warps = data.getWarps();
            levelName = data.getLevelName();
            pendingTeleports = new HashMap<>(data.pendingTeleports);
            mutes = new HashMap<>(data.mutes);
        });
    }

    public CompoundTag writeNbt() {
        CompoundTag tag = new CompoundTag();
        tag.put("worldData",CODEC.encodeStart(NbtOps.INSTANCE, this).resultOrPartial(LOGGER::error).orElse(null));
        return tag;
    }

    public void createWarp(String name, ServerPlayer serverPlayer) {
        this.warps.addLocation(name, SyrupTeleports.capture(serverPlayer));
        triggerUpdate();
    }

    public void deleteWarp(String name) {
        this.warps.removeLocation(name);
        triggerUpdate();
    }

    public void setPendingTeleport(UUID playerId, TeleportTarget target) {
        pendingTeleports.put(playerId.toString(), target);
        triggerUpdate();
    }

    public Optional<TeleportTarget> getPendingTeleport(UUID playerId) {
        return Optional.ofNullable(pendingTeleports.get(playerId.toString()));
    }

    public void clearPendingTeleport(UUID playerId) {
        if (pendingTeleports.remove(playerId.toString()) != null) triggerUpdate();
    }

    /** Stores or replaces a mute record for {@code playerId} and marks world data dirty. */
    public void setMute(UUID playerId, MuteEntry entry) {
        mutes.put(playerId.toString(), entry);
        triggerUpdate();
    }

    /** Returns the stored mute record for {@code playerId}, if present. */
    public Optional<MuteEntry> getMute(UUID playerId) {
        return Optional.ofNullable(mutes.get(playerId.toString()));
    }

    /** Removes a mute record for {@code playerId}, returning true if one existed. */
    public boolean clearMute(UUID playerId) {
        if (mutes.remove(playerId.toString()) != null) {
            triggerUpdate();
            return true;
        }
        return false;
    }

    /** Returns an immutable copy of all stored mute entries keyed by player UUID string. */
    public Map<String, MuteEntry> getMutesSnapshot() {
        return Map.copyOf(mutes);
    }

}
