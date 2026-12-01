package net.syrupstudios.syrupessentials.util;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import lombok.NoArgsConstructor;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.syrupstudios.syruplibrary.teleport.SyrupTeleports;
import net.syrupstudios.syruplibrary.teleport.TeleportResult;
import net.syrupstudios.syruplibrary.teleport.TeleportTarget;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.Supplier;

@NoArgsConstructor
public class TeleportManager {
    private static final Map<UUID, TeleportRequest> TELEPORT_APPROVAL_REQUESTS = new HashMap<>();
    private static final Map<UUID, Map<TeleportType, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, PendingWarmup> PENDING_WARMUPS = new HashMap<>();
    private static final Set<Block> HAZARDOUS_GROUND_BLOCKS = Set.of(
            Blocks.LAVA,
            Blocks.MAGMA_BLOCK,
            Blocks.CACTUS,
            Blocks.FIRE,
            Blocks.SOUL_FIRE,
            Blocks.CAMPFIRE,
            Blocks.SOUL_CAMPFIRE,
            Blocks.SWEET_BERRY_BUSH,
            Blocks.POWDER_SNOW,
            Blocks.WITHER_ROSE,
            Blocks.POINTED_DRIPSTONE,
            Blocks.NETHER_PORTAL,
            Blocks.END_PORTAL,
            Blocks.END_GATEWAY
    );
    private static final Set<Block> HAZARDOUS_PASSABLE_BLOCKS = Set.of(
            Blocks.LAVA,
            Blocks.FIRE,
            Blocks.SOUL_FIRE,
            Blocks.SWEET_BERRY_BUSH,
            Blocks.POWDER_SNOW,
            Blocks.WITHER_ROSE,
            Blocks.COBWEB,
            Blocks.NETHER_PORTAL,
            Blocks.END_PORTAL,
            Blocks.END_GATEWAY
    );
    private static long currentTick;
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Supported player teleport command types that share cooldown and warmup handling. */
    public enum TeleportType {
        HOME("/home"),
        WARP("/warp"),
        SPAWN("/spawn"),
        BACK("/back"),
        TPA("/tpa"),
        RTP("/rtp");

        private final String label;

        TeleportType(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        private SyrupEssentialsConfig.TeleportCommandSettings settings() {
            SyrupEssentialsConfig.Teleportation teleportation = SyrupEssentialsConfig.get().teleportation();
            return switch (this) {
                case HOME -> teleportation.home();
                case WARP -> teleportation.warp();
                case SPAWN -> teleportation.spawn();
                case BACK -> teleportation.back();
                case TPA -> teleportation.tpa();
                case RTP -> teleportation.rtp();
            };
        }

        public int cooldownSeconds() {
            return Math.max(0, settings().cooldownSeconds());
        }

        public int warmupSeconds() {
            return Math.max(0, settings().warmupSeconds());
        }
    }

    private static final class PendingWarmup {
        private final UUID playerId;
        private final TeleportType type;
        private final Supplier<Optional<TeleportTarget>> targetSupplier;
        private final boolean addToTeleportHistory;
        private final Consumer<TeleportTarget> onSuccess;
        private final ResourceKey<Level> startDimension;
        private final Vec3 startPos;
        private float lastHealth;
        private final long executeAtTick;
        private int lastSecondsDisplayed;

        private PendingWarmup(
                UUID playerId,
                TeleportType type,
                Supplier<Optional<TeleportTarget>> targetSupplier,
                boolean addToTeleportHistory,
                Consumer<TeleportTarget> onSuccess,
                ResourceKey<Level> startDimension,
                Vec3 startPos,
                float lastHealth,
                long executeAtTick,
                int warmupSeconds
        ) {
            this.playerId = playerId;
            this.type = type;
            this.targetSupplier = targetSupplier;
            this.addToTeleportHistory = addToTeleportHistory;
            this.onSuccess = onSuccess;
            this.startDimension = startDimension;
            this.startPos = startPos;
            this.lastHealth = lastHealth;
            this.executeAtTick = executeAtTick;
            this.lastSecondsDisplayed = warmupSeconds;
        }
    }

    /** Returns the canonical {@code namespace:path} identifier for a dimension key. */
    public static String dimensionId(ResourceKey<Level> dimension) {
        //? if >=1.21.11 {
        /*return dimension.identifier().toString();
        *///?} else {
        return dimension.location().toString();
        //?}
    }

    /** Returns the overworld spawn block position across supported Minecraft versions. */
    public static BlockPos getWorldSpawnPos(ServerLevel level) {
        //? if >=1.21.11 {
        /*return level.getRespawnData().pos();
        *///?} else {
        return level.getSharedSpawnPos();
        //?}
    }

    private static int getMinY(ServerLevel level) {
        //? if >=1.21.11 {
        /*return level.getMinY();
        *///?} else {
        return level.getMinBuildHeight();
        //?}
    }

    private static int getMaxY(ServerLevel level) {
        //? if >=1.21.11 {
        /*return level.getMaxY();
        *///?} else {
        return level.getMaxBuildHeight();
        //?}
    }

    private static boolean isDimensionInList(ResourceKey<Level> dimension, List<String> entries) {
        if (entries == null || entries.isEmpty()) {
            return false;
        }
        String id = dimensionId(dimension).toLowerCase(Locale.ROOT);
        for (String entry : entries) {
            if (entry != null && entry.trim().toLowerCase(Locale.ROOT).equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when player teleportation is globally blocked for {@code dimension}. */
    public static boolean isTeleportBlocked(ResourceKey<Level> dimension) {
        return isDimensionInList(dimension, SyrupEssentialsConfig.get().teleportation().restrictions().blockedDimensions());
    }

    /** Returns true when {@code /sethome} is disallowed in {@code dimension}. */
    public static boolean isSetHomeBlocked(ResourceKey<Level> dimension) {
        SyrupEssentialsConfig.Restrictions restrictions = SyrupEssentialsConfig.get().teleportation().restrictions();
        return isTeleportBlocked(dimension) || isDimensionInList(dimension, restrictions.sethomeBlockedDimensions());
    }

    /** Returns true when {@code /back} cannot be used from or into {@code dimension}. */
    public static boolean isBackBlocked(ResourceKey<Level> dimension) {
        SyrupEssentialsConfig.Restrictions restrictions = SyrupEssentialsConfig.get().teleportation().restrictions();
        return isTeleportBlocked(dimension) || isDimensionInList(dimension, restrictions.backBlockedDimensions());
    }

    /** Returns true when {@code /rtp} is allowed in {@code dimension}. */
    public static boolean isRtpAllowed(ResourceKey<Level> dimension) {
        SyrupEssentialsConfig.Rtp rtp = SyrupEssentialsConfig.get().teleportation().rtp();
        if (isTeleportBlocked(dimension) || isDimensionInList(dimension, rtp.blockedDimensions())) {
            return false;
        }
        List<String> allowed = rtp.allowedDimensions();
        return allowed.isEmpty() || isDimensionInList(dimension, allowed);
    }

    private static Optional<String> checkDimension(TeleportType type, ResourceKey<Level> dimension, boolean isOrigin) {
        if (type == TeleportType.RTP && !isRtpAllowed(dimension)) {
            return Optional.of("Random teleportation is not allowed in " + dimensionId(dimension) + ".");
        }
        if (type == TeleportType.BACK && isBackBlocked(dimension)) {
            String verb = isOrigin ? "from" : "to";
            return Optional.of("/back cannot teleport " + verb + " " + dimensionId(dimension) + ".");
        }
        if (isTeleportBlocked(dimension)) {
            String verb = isOrigin ? "from" : "to";
            return Optional.of("Teleportation " + verb + " " + dimensionId(dimension) + " is disabled.");
        }
        return Optional.empty();
    }

    /** Checks both the player's current dimension and a known destination dimension. */
    public static Optional<String> checkOriginAndDestination(
            ServerPlayer player, TeleportType type, ResourceKey<Level> destination) {
        Optional<String> originError = checkDimension(type, player.level().dimension(), true);
        if (originError.isPresent()) {
            return originError;
        }
        return checkDimension(type, destination, false);
    }

    /** Returns true if {@code playerId} is currently waiting on a teleport warmup. */
    public static boolean hasPendingWarmup(UUID playerId) {
        return PENDING_WARMUPS.containsKey(playerId);
    }

    /** Discards any active teleport warmup when a player disconnects. */
    public static void cancelWarmup(UUID playerId) {
        PENDING_WARMUPS.remove(playerId);
    }

    /** Returns remaining whole seconds of cooldown for {@code type}, or {@code 0} when ready. */
    public static long getRemainingCooldownSeconds(UUID playerId, TeleportType type) {
        int configuredSeconds = type.cooldownSeconds();
        if (configuredSeconds <= 0) {
            return 0;
        }
        Map<TeleportType, Long> byType = COOLDOWNS.get(playerId);
        if (byType == null) {
            return 0;
        }
        Long expiresAtTick = byType.get(type);
        if (expiresAtTick == null) {
            return 0;
        }
        long remainingTicks = expiresAtTick - currentTick;
        if (remainingTicks <= 0) {
            byType.remove(type);
            if (byType.isEmpty()) {
                COOLDOWNS.remove(playerId);
            }
            return 0;
        }
        return (long) Math.ceil(remainingTicks / 20.0);
    }

    private static void setCooldown(UUID playerId, TeleportType type) {
        int configuredSeconds = type.cooldownSeconds();
        if (configuredSeconds <= 0) {
            return;
        }
        COOLDOWNS.computeIfAbsent(playerId, id -> new HashMap<>())
                .put(type, currentTick + configuredSeconds * 20L);
    }

    /**
     * Checks warmup, cooldown, and dimension rules before starting or immediately running a teleport.
     *
     * @return {@code true} if the teleport executed or entered warmup, {@code false} if rejected.
     */
    public static boolean scheduleTeleport(
            CommandSourceStack feedbackSource,
            ServerPlayer player,
            TeleportType type,
            Supplier<Optional<TeleportTarget>> targetSupplier,
            boolean addToTeleportHistory,
            Consumer<TeleportTarget> onSuccess
    ) {
        Optional<String> preflight = validateTeleportStart(player, type);
        if (preflight.isPresent()) {
            feedbackSource.sendFailure(Component.literal(preflight.get()));
            return false;
        }

        int warmupSeconds = type.warmupSeconds();
        if (warmupSeconds <= 0) {
            Optional<TeleportTarget> maybeTarget = targetSupplier.get();
            if (maybeTarget.isEmpty()) {
                feedbackSource.sendFailure(Component.literal("Destination is no longer available."));
                return false;
            }
            TeleportTarget target = maybeTarget.get();
            Optional<String> dimensionError = checkOriginAndDestination(player, type, target.dimension());
            if (dimensionError.isPresent()) {
                feedbackSource.sendFailure(Component.literal(dimensionError.get()));
                return false;
            }
            if (!teleportPlayer(target, player, addToTeleportHistory)) {
                return false;
            }
            setCooldown(player.getUUID(), type);
            onSuccess.accept(target);
            return true;
        }

        PENDING_WARMUPS.put(
                player.getUUID(),
                new PendingWarmup(
                        player.getUUID(),
                        type,
                        targetSupplier,
                        addToTeleportHistory,
                        onSuccess,
                        player.level().dimension(),
                        player.position(),
                        player.getHealth(),
                        currentTick + warmupSeconds * 20L,
                        warmupSeconds
                )
        );
        feedbackSource.sendSuccess(() -> Component.literal(
                "Teleporting in " + warmupSeconds + "s. Do not move or take damage."
        ).withStyle(ChatFormatting.YELLOW), false);
        player.sendSystemMessage(Component.literal("Teleporting in " + warmupSeconds + "s...")
                .withStyle(ChatFormatting.YELLOW), true);
        return true;
    }

    private static Optional<String> validateTeleportStart(ServerPlayer player, TeleportType type) {
        if (hasPendingWarmup(player.getUUID())) {
            return Optional.of("You already have a teleport in progress.");
        }
        long remaining = getRemainingCooldownSeconds(player.getUUID(), type);
        if (remaining > 0) {
            return Optional.of("You must wait " + remaining + "s before using " + type.label() + " again.");
        }
        return checkDimension(type, player.level().dimension(), true);
    }

    /** Sends a TPA or TPA-Here request after checking dimension and cooldown restrictions. */
    public static int teleportRequest(
            CommandSourceStack source,
            ServerPlayer sender,
            MinecraftServer server,
            String destinationPlayerName,
            boolean isTpaHere
    ) {
        ServerPlayer receiver = server.getPlayerList().getPlayerByName(destinationPlayerName);
        if (receiver == null) {
            source.sendFailure(Component.literal("Unable to Send Teleport Request"));
            return 0;
        }
        if (receiver.getUUID().equals(sender.getUUID())) {
            source.sendFailure(Component.literal("You are already where you are...??"));
            return 0;
        }

        ServerPlayer mover = isTpaHere ? receiver : sender;
        ServerPlayer anchor = isTpaHere ? sender : receiver;
        Optional<String> blocked = checkOriginAndDestination(mover, TeleportType.TPA, anchor.level().dimension());
        if (blocked.isPresent()) {
            source.sendFailure(Component.literal(blocked.get()));
            return 0;
        }
        if (hasPendingWarmup(mover.getUUID())) {
            source.sendFailure(Component.literal(
                    mover == sender ? "You already have a teleport in progress."
                            : mover.getName().getString() + " already has a teleport in progress."));
            return 0;
        }
        long remaining = getRemainingCooldownSeconds(mover.getUUID(), TeleportType.TPA);
        if (remaining > 0) {
            source.sendFailure(Component.literal(
                    mover == sender ? "You must wait " + remaining + "s before using /tpa again."
                            : mover.getName().getString() + " must wait " + remaining + "s before another TPA teleport."));
            return 0;
        }

        TELEPORT_APPROVAL_REQUESTS.put(
                sender.getUUID(),
                new TeleportRequest(
                        receiver.getUUID(),
                        sender,
                        currentTick + SyrupEssentialsConfig.get().teleportation().tpa().requestTimeoutSeconds() * 20L,
                        isTpaHere
                )
        );
        receiver.sendSystemMessage(createTeleportRequestMessage(sender, receiver, isTpaHere));
        return 1;
    }

    private static Component createTeleportRequestMessage(
            ServerPlayer sender,
            ServerPlayer receiver,
            boolean isTpaHere
    ) {
        String senderName = sender.getDisplayName().getString();
        String receiverName = receiver.getDisplayName().getString();

        MutableComponent header;
        if (isTpaHere) {
            header = Component.literal("Teleport-Here request: ")
                    .withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("[ ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(receiverName).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" ➤ ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(senderName).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" ]").withStyle(ChatFormatting.WHITE));
        } else {
            header = Component.literal("Teleport request: ")
                    .withStyle(ChatFormatting.WHITE)
                    .append(Component.literal("[ ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(senderName).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" ➤ ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(receiverName).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" ]").withStyle(ChatFormatting.WHITE));
        }

        return header
                .append(Component.literal("\n Select an option: ")
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.literal("Accept ✔")
                        .withStyle(style -> style
                                .withColor(ChatFormatting.GREEN)
                                .withBold(true)
                                //? if >=1.21.11 {
                                /*.withClickEvent(new ClickEvent.RunCommand(
                                        CommandUtil.commandPath("tpaccept " + sender.getUUID())))
                                .withHoverEvent(new HoverEvent.ShowText(
                                        Component.literal("Accept teleport request")))*///?} else {
                                .withClickEvent(new ClickEvent(
                                        ClickEvent.Action.RUN_COMMAND,
                                        CommandUtil.commandPath("tpaccept " + sender.getUUID())
                                ))
                                .withHoverEvent(new HoverEvent(
                                        HoverEvent.Action.SHOW_TEXT,
                                        Component.literal("Accept teleport request")
                                ))
                                //?}
                        ))
                .append(Component.literal(" | ")
                        .withStyle(ChatFormatting.WHITE))
                .append(Component.literal("Deny ✘")
                        .withStyle(style -> style
                                .withColor(ChatFormatting.RED)
                                .withBold(true)
                                //? if >=1.21.11 {
                                /*.withClickEvent(new ClickEvent.RunCommand(
                                        CommandUtil.commandPath("tpdeny " + sender.getUUID())))
                                .withHoverEvent(new HoverEvent.ShowText(
                                        Component.literal("Deny teleport request")))*///?} else {
                                .withClickEvent(new ClickEvent(
                                        ClickEvent.Action.RUN_COMMAND,
                                        CommandUtil.commandPath("tpdeny " + sender.getUUID())
                                ))
                                .withHoverEvent(new HoverEvent(
                                        HoverEvent.Action.SHOW_TEXT,
                                        Component.literal("Deny teleport request")
                                ))
                                //?}
                        ));
    }

    public static int tpaRequest(CommandSourceStack source, ServerPlayer sender, MinecraftServer server, String targetName) {
        return teleportRequest(source, sender, server, targetName, false);
    }

    public static int tpaHereRequest(CommandSourceStack source, ServerPlayer sender, MinecraftServer server, String targetName) {
        return teleportRequest(source, sender, server, targetName, true);
    }

    public static int approveTeleportRequest(ServerPlayer receiver) {
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.getUUID()))
                        .findFirst();
        return processTeleportRequestApproval(receiver, possibleTeleportRequest);
    }

    public static int approveTeleportRequestPlayer(ServerPlayer receiver, ServerPlayer target) {
        if (target == null) {
            receiver.sendSystemMessage(Component.literal("Teleport Request Has Expired"));
            return 0;
        }
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.getUUID())
                                && tr.getSenderPlayer().getUUID().equals(target.getUUID()))
                        .findFirst();
        return processTeleportRequestApproval(receiver, possibleTeleportRequest);
    }

    private static int processTeleportRequestApproval(
            ServerPlayer receiver,
            Optional<TeleportRequest> possibleTeleportRequest
    ) {
        if (possibleTeleportRequest.isEmpty()) {
            receiver.sendSystemMessage(Component.literal("Teleport Request Has Expired"));
            return 0;
        }

        TeleportRequest request = possibleTeleportRequest.get();
        MinecraftServer server = ((ServerLevel) receiver.level()).getServer();
        ServerPlayer sender = server.getPlayerList().getPlayer(request.getSenderPlayer().getUUID());
        if (sender == null || sender.isRemoved() || sender.hasDisconnected()) {
            TELEPORT_APPROVAL_REQUESTS.remove(request.getSenderPlayer().getUUID());
            receiver.sendSystemMessage(Component.literal("Teleport Request Has Expired"));
            return 0;
        }

        boolean tpaHere = request.isTpaHere();
        ServerPlayer mover = tpaHere ? receiver : sender;
        ServerPlayer anchor = tpaHere ? sender : receiver;
        UUID anchorId = anchor.getUUID();

        Optional<String> preflight = validateTeleportStart(mover, TeleportType.TPA);
        if (preflight.isPresent()) {
            receiver.sendSystemMessage(Component.literal(preflight.get()).withStyle(ChatFormatting.RED));
            return 0;
        }
        Optional<String> blocked = checkOriginAndDestination(mover, TeleportType.TPA, anchor.level().dimension());
        if (blocked.isPresent()) {
            receiver.sendSystemMessage(Component.literal(blocked.get()).withStyle(ChatFormatting.RED));
            return 0;
        }

        TELEPORT_APPROVAL_REQUESTS.remove(sender.getUUID());
        sendApprovalMessages(receiver, sender, tpaHere);
        boolean scheduled = scheduleTeleport(
                mover.createCommandSourceStack(),
                mover,
                TeleportType.TPA,
                () -> {
                    ServerPlayer target = server.getPlayerList().getPlayer(anchorId);
                    if (target == null || target.isRemoved() || target.hasDisconnected()) {
                        return Optional.empty();
                    }
                    return Optional.of(SyrupTeleports.capture(target));
                },
                true,
                target -> { }
        );
        return scheduled ? 1 : 0;
    }

    private static void sendApprovalMessages(ServerPlayer receiver, ServerPlayer sender, boolean tpaHere) {
        if (!tpaHere) {
            sender.sendSystemMessage(Component.literal("Teleport Request Approved, Teleporting.."));
            receiver.sendSystemMessage(Component.literal(
                    "Teleport Request Approved, Teleporting "
                            + sender.getDisplayName().getString()
                            + " to you.."
            ));
        } else {
            sender.sendSystemMessage(Component.literal(
                    receiver.getDisplayName().getString()
                            + " approved your request. Teleporting them to you.."
            ));
            receiver.sendSystemMessage(Component.literal(
                    "Teleport Request Approved, Teleporting you to "
                            + sender.getDisplayName().getString()
                            + ".."
            ));
        }
    }

    public static int denyTeleportRequest(ServerPlayer receiver) {
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.getUUID()))
                        .findFirst();
        return processTeleportRequestDenial(receiver, possibleTeleportRequest);
    }

    public static int denyTeleportRequestPlayer(ServerPlayer receiver, ServerPlayer target) {
        if (target == null) {
            receiver.sendSystemMessage(Component.literal("No currently pending teleports found."));
            return 0;
        }
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.getUUID())
                                && tr.getSenderPlayer().getUUID().equals(target.getUUID()))
                        .findFirst();
        return processTeleportRequestDenial(receiver, possibleTeleportRequest);
    }

    private static int processTeleportRequestDenial(
            ServerPlayer receiver,
            Optional<TeleportRequest> possibleTeleportRequest
    ) {
        if (possibleTeleportRequest.isPresent()) {
            TeleportRequest request = possibleTeleportRequest.get();
            MinecraftServer server = ((ServerLevel) receiver.level()).getServer();
            ServerPlayer sender = server.getPlayerList().getPlayer(request.getSenderPlayer().getUUID());
            if (sender != null) {
                sender.sendSystemMessage(Component.literal("Teleport Request Denied."));
            }
            receiver.sendSystemMessage(Component.literal("Teleport Request Denied."));
            TELEPORT_APPROVAL_REQUESTS.remove(request.getSenderPlayer().getUUID());
            return 1;
        }
        receiver.sendSystemMessage(Component.literal("No currently pending teleports found."));
        return 0;
    }

    public static boolean teleportPlayer(TeleportTarget target, ServerPlayer serverPlayer, boolean addToTeleportHistory) {
        PlayerData player = DataManager.getOrCreatePlayer(serverPlayer).orElseThrow();
        if (addToTeleportHistory) {
            player.addTeleportHistory(serverPlayer);
        }
        return SyrupTeleports.teleport(
                serverPlayer,
                target
        ) == TeleportResult.SUCCESS;
    }

    /** Advances request timeouts and pending warmup countdowns once per server tick. */
    public void onServerTick(MinecraftServer server) {
        currentTick++;

        TELEPORT_APPROVAL_REQUESTS.entrySet().removeIf(entry -> {
            if (currentTick >= entry.getValue().getExpiresAtTick()) {
                ServerPlayer sender = server.getPlayerList().getPlayer(entry.getKey());
                if (sender != null) {
                    sender.sendSystemMessage(Component.literal("Teleport Request Timed Out."));
                }
                return true;
            }
            return false;
        });

        if (PENDING_WARMUPS.isEmpty()) {
            return;
        }
        List<PendingWarmup> snapshot = new ArrayList<>(PENDING_WARMUPS.values());
        for (PendingWarmup warmup : snapshot) {
            tickWarmup(server, warmup);
        }
    }

    private static void tickWarmup(MinecraftServer server, PendingWarmup warmup) {
        ServerPlayer player = server.getPlayerList().getPlayer(warmup.playerId);
        if (player == null || player.isRemoved() || !player.isAlive() || player.hasDisconnected()) {
            PENDING_WARMUPS.remove(warmup.playerId);
            return;
        }
        if (!player.level().dimension().equals(warmup.startDimension)) {
            cancelWarmupWithMessage(player, "Teleport cancelled.");
            return;
        }

        SyrupEssentialsConfig.Warmup cfg = SyrupEssentialsConfig.get().teleportation().warmup();
        if (cfg.cancelOnMove()) {
            double maxDist = Math.max(0.0, cfg.maxMoveDistance());
            if (player.position().distanceToSqr(warmup.startPos) > maxDist * maxDist) {
                cancelWarmupWithMessage(player, "Teleport cancelled because you moved.");
                return;
            }
        }
        if (cfg.cancelOnDamage()) {
            if (player.hurtTime > 0 || player.getHealth() < warmup.lastHealth) {
                cancelWarmupWithMessage(player, "Teleport cancelled because you took damage.");
                return;
            }
            warmup.lastHealth = Math.max(warmup.lastHealth, player.getHealth());
        }

        if (currentTick < warmup.executeAtTick) {
            int remaining = (int) Math.ceil((warmup.executeAtTick - currentTick) / 20.0);
            if (remaining > 0 && remaining < warmup.lastSecondsDisplayed) {
                warmup.lastSecondsDisplayed = remaining;
                player.sendSystemMessage(Component.literal("Teleporting in " + remaining + "s...")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
            return;
        }

        PENDING_WARMUPS.remove(warmup.playerId);
        Optional<TeleportTarget> maybeTarget = warmup.targetSupplier.get();
        if (maybeTarget.isEmpty()) {
            player.sendSystemMessage(Component.literal("Teleport cancelled: destination is no longer available.")
                    .withStyle(ChatFormatting.RED));
            return;
        }
        TeleportTarget target = maybeTarget.get();
        Optional<String> dimensionError = checkOriginAndDestination(player, warmup.type, target.dimension());
        if (dimensionError.isPresent()) {
            player.sendSystemMessage(Component.literal(dimensionError.get()).withStyle(ChatFormatting.RED));
            return;
        }
        try {
            if (teleportPlayer(target, player, warmup.addToTeleportHistory)) {
                setCooldown(player.getUUID(), warmup.type);
                warmup.onSuccess.accept(target);
            }
        } catch (Exception e) {
            LOGGER.error("Error executing warmup teleport for {}", player.getName().getString(), e);
        }
    }

    private static void cancelWarmupWithMessage(ServerPlayer player, String reason) {
        PENDING_WARMUPS.remove(player.getUUID());
        Component message = Component.literal(reason).withStyle(ChatFormatting.RED);
        player.sendSystemMessage(message);
        player.sendSystemMessage(message, true);
    }

    public void flush() {
        TELEPORT_APPROVAL_REQUESTS.clear();
        COOLDOWNS.clear();
        PENDING_WARMUPS.clear();
        currentTick = 0;
    }

    /** Searches for a safe, non-fluid random landing spot inside the configured radius and world border. */
    public static Optional<TeleportTarget> findRandomSafeLocation(ServerLevel level, ServerPlayer player) {
        SyrupEssentialsConfig.Rtp rtp = SyrupEssentialsConfig.get().teleportation().rtp();
        int minDistance = Math.min(rtp.minDistance(), rtp.maxDistance());
        int maxDistance = Math.max(rtp.minDistance(), rtp.maxDistance());

        int centerX;
        int centerZ;
        if (rtp.centerOnPlayer()) {
            centerX = player.getBlockX();
            centerZ = player.getBlockZ();
        } else if (level.dimension().equals(Level.OVERWORLD)) {
            BlockPos spawnPos = getWorldSpawnPos(level);
            centerX = spawnPos.getX();
            centerZ = spawnPos.getZ();
        } else {
            WorldBorder border = level.getWorldBorder();
            centerX = (int) Math.floor(border.getCenterX());
            centerZ = (int) Math.floor(border.getCenterZ());
        }

        WorldBorder border = level.getWorldBorder();
        double minBorderX = border.getMinX() + 2;
        double maxBorderX = border.getMaxX() - 2;
        double minBorderZ = border.getMinZ() + 2;
        double maxBorderZ = border.getMaxZ() - 2;
        boolean hasCeiling = level.dimensionType().hasCeiling();
        ThreadLocalRandom random = ThreadLocalRandom.current();

        double minSq = (double) minDistance * minDistance;
        double maxSq = (double) maxDistance * maxDistance;

        for (int attempt = 0; attempt < rtp.maxAttempts(); attempt++) {
            double radius = maxSq <= minSq ? minDistance
                    : Math.sqrt(minSq + random.nextDouble() * (maxSq - minSq));
            double angle = random.nextDouble() * Math.PI * 2.0;
            int x = centerX + (int) Math.round(Math.cos(angle) * radius);
            int z = centerZ + (int) Math.round(Math.sin(angle) * radius);

            if (x < minBorderX || x > maxBorderX || z < minBorderZ || z > maxBorderZ) {
                continue;
            }
            if (rtp.avoidOceans() && !hasCeiling) {
                Holder<Biome> biome = level.getBiome(new BlockPos(x, 64, z));
                if (biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_DEEP_OCEAN)) {
                    continue;
                }
            }

            level.getChunk(x >> 4, z >> 4);
            Optional<BlockPos> landing = findColumnLanding(level, x, z, hasCeiling);
            if (landing.isPresent()) {
                BlockPos pos = landing.get();
                return Optional.of(new TeleportTarget(
                        level.dimension(),
                        new Vec3(x + 0.5, pos.getY(), z + 0.5),
                        player.getYRot(),
                        player.getXRot()
                ));
            }
        }
        return Optional.empty();
    }

    private static Optional<BlockPos> findColumnLanding(ServerLevel level, int x, int z, boolean hasCeiling) {
        if (!hasCeiling) {
            int feetY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos feet = new BlockPos(x, feetY, z);
            return isSafeLandingSpot(level, feet) ? Optional.of(feet) : Optional.empty();
        }
        int minY = getMinY(level) + 2;
        int maxY = Math.min(getMaxY(level) - 2, level.dimensionType().logicalHeight() - 3);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = maxY; y >= minY; y--) {
            cursor.set(x, y, z);
            if (isSafeLandingSpot(level, cursor)) {
                return Optional.of(cursor.immutable());
            }
        }
        return Optional.empty();
    }

    private static boolean isSafeLandingSpot(ServerLevel level, BlockPos feetPos) {
        int y = feetPos.getY();
        if (y <= getMinY(level) || y >= getMaxY(level) - 1) {
            return false;
        }
        BlockPos groundPos = feetPos.below();
        BlockState ground = level.getBlockState(groundPos);
        if (ground.getCollisionShape(level, groundPos).isEmpty()
                || !ground.getFluidState().isEmpty()
                || HAZARDOUS_GROUND_BLOCKS.contains(ground.getBlock())) {
            return false;
        }
        return isSafePassable(level, feetPos) && isSafePassable(level, feetPos.above());
    }

    private static boolean isSafePassable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty()
                && state.getFluidState().isEmpty()
                && !HAZARDOUS_PASSABLE_BLOCKS.contains(state.getBlock());
    }

    public static int jump(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = (ServerLevel) player.level();
        double maxDistance = SyrupEssentialsConfig.get().teleportation().jump().maxDistance();
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = start.add(look.scale(maxDistance));

        BlockHitResult hitResult = level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));

        if (hitResult.getType() == HitResult.Type.MISS) {
            player.sendSystemMessage(
                    Component.literal("No block in sight."));
            return 0;
        }
        BlockPos lookedAtBlock = hitResult.getBlockPos();
        BlockPos topOfColumn = level.getHeightmapPos(
                Heightmap.Types.MOTION_BLOCKING,
                lookedAtBlock
        );
        TeleportManager.teleportPlayer(
                new TeleportTarget(level.dimension(), Vec3.atCenterOf(topOfColumn), player.getYRot(), player.getXRot()),
                player,
                true
        );
        player.sendSystemMessage(
                Component.literal("Jumped to targeted block."));
        return 1;
    }
}
