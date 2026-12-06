package net.syrupstudios.syrupessentials.util;

import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.api.server.SyrupServer;
import net.syrupstudios.syruplibrary.api.world.SyrupLocation;
import net.syrupstudios.syruplibrary.api.world.SyrupTeleportResult;
import net.syrupstudios.syruplibrary.api.world.SyrupWorldBorder;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.TextComponent;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.event.ClickEvent;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.event.HoverEvent;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.NamedTextColor;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.format.TextDecoration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class TeleportManager {
    private static final Map<UUID, TeleportRequest> TELEPORT_APPROVAL_REQUESTS = new HashMap<>();
    private static final Map<UUID, Map<TeleportType, Long>> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, PendingWarmup> PENDING_WARMUPS = new HashMap<>();
    private static long currentTick;
    private static final Logger LOGGER = LoggerFactory.getLogger("Syrup Essentials");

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
        private final Supplier<Optional<SyrupLocation>> targetSupplier;
        private final boolean addToTeleportHistory;
        private final Consumer<SyrupLocation> onSuccess;
        private final String startDimension;
        private final double startX;
        private final double startY;
        private final double startZ;
        private float lastHealth;
        private final long executeAtTick;
        private int lastSecondsDisplayed;

        private PendingWarmup(
                UUID playerId,
                TeleportType type,
                Supplier<Optional<SyrupLocation>> targetSupplier,
                boolean addToTeleportHistory,
                Consumer<SyrupLocation> onSuccess,
                SyrupLocation start,
                float lastHealth,
                long executeAtTick,
                int warmupSeconds
        ) {
            this.playerId = playerId;
            this.type = type;
            this.targetSupplier = targetSupplier;
            this.addToTeleportHistory = addToTeleportHistory;
            this.onSuccess = onSuccess;
            this.startDimension = start.dimension();
            this.startX = start.x();
            this.startY = start.y();
            this.startZ = start.z();
            this.lastHealth = lastHealth;
            this.executeAtTick = executeAtTick;
            this.lastSecondsDisplayed = warmupSeconds;
        }
    }

    private static boolean isDimensionInList(String dimension, List<String> entries) {
        if (entries == null || entries.isEmpty()) {
            return false;
        }
        String id = dimension.toLowerCase(Locale.ROOT);
        for (String entry : entries) {
            if (entry != null && entry.trim().toLowerCase(Locale.ROOT).equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when player teleportation is globally blocked for {@code dimension}. */
    public static boolean isTeleportBlocked(String dimension) {
        return isDimensionInList(dimension, SyrupEssentialsConfig.get().teleportation().restrictions().blockedDimensions());
    }

    /** Returns true when {@code /sethome} is disallowed in {@code dimension}. */
    public static boolean isSetHomeBlocked(String dimension) {
        SyrupEssentialsConfig.Restrictions restrictions = SyrupEssentialsConfig.get().teleportation().restrictions();
        return isTeleportBlocked(dimension) || isDimensionInList(dimension, restrictions.sethomeBlockedDimensions());
    }

    /** Returns true when {@code /back} cannot be used from or into {@code dimension}. */
    public static boolean isBackBlocked(String dimension) {
        SyrupEssentialsConfig.Restrictions restrictions = SyrupEssentialsConfig.get().teleportation().restrictions();
        return isTeleportBlocked(dimension) || isDimensionInList(dimension, restrictions.backBlockedDimensions());
    }

    /** Returns true when {@code /rtp} is allowed in {@code dimension}. */
    public static boolean isRtpAllowed(String dimension) {
        SyrupEssentialsConfig.Rtp rtp = SyrupEssentialsConfig.get().teleportation().rtp();
        if (isTeleportBlocked(dimension) || isDimensionInList(dimension, rtp.blockedDimensions())) {
            return false;
        }
        List<String> allowed = rtp.allowedDimensions();
        return allowed.isEmpty() || isDimensionInList(dimension, allowed);
    }

    private static Optional<String> checkDimension(TeleportType type, String dimension, boolean isOrigin) {
        if (type == TeleportType.RTP && !isRtpAllowed(dimension)) {
            return Optional.of("Random teleportation is not allowed in " + dimension + ".");
        }
        if (type == TeleportType.BACK && isBackBlocked(dimension)) {
            String verb = isOrigin ? "from" : "to";
            return Optional.of("/back cannot teleport " + verb + " " + dimension + ".");
        }
        if (isTeleportBlocked(dimension)) {
            String verb = isOrigin ? "from" : "to";
            return Optional.of("Teleportation " + verb + " " + dimension + " is disabled.");
        }
        return Optional.empty();
    }

    /** Checks both the player's current dimension and a known destination dimension. */
    public static Optional<String> checkOriginAndDestination(SyrupPlayer player, TeleportType type, String destination) {
        if (!player.isOnline()) {
            return Optional.of("That player is offline.");
        }
        Optional<String> originError = checkDimension(type, player.location().dimension(), true);
        if (originError.isPresent()) {
            return originError;
        }
        return checkDimension(type, destination, false);
    }

    /** Checks the mover against the anchor's dimension. An offline anchor is rejected before its location is read. */
    private static Optional<String> checkOriginAndAnchor(SyrupPlayer mover, SyrupPlayer anchor) {
        if (!anchor.isOnline()) {
            return Optional.of("That player is offline.");
        }
        return checkOriginAndDestination(mover, TeleportType.TPA, anchor.location().dimension());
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
     * Messages go to {@code player}, the player who runs the teleport.
     *
     * @return {@code true} if the teleport executed or entered warmup, {@code false} if rejected.
     */
    public static boolean scheduleTeleport(
            SyrupPlayer player,
            TeleportType type,
            Supplier<Optional<SyrupLocation>> targetSupplier,
            boolean addToTeleportHistory,
            Consumer<SyrupLocation> onSuccess
    ) {
        Optional<String> preflight = validateTeleportStart(player, type);
        if (preflight.isPresent()) {
            sendFailure(player, preflight.get());
            return false;
        }

        int warmupSeconds = type.warmupSeconds();
        if (warmupSeconds <= 0) {
            Optional<SyrupLocation> maybeTarget = targetSupplier.get();
            if (maybeTarget.isEmpty()) {
                sendFailure(player, "Destination is no longer available.");
                return false;
            }
            SyrupLocation target = maybeTarget.get();
            Optional<String> dimensionError = checkOriginAndDestination(player, type, target.dimension());
            if (dimensionError.isPresent()) {
                sendFailure(player, dimensionError.get());
                return false;
            }
            if (!teleportPlayer(target, player, addToTeleportHistory)) {
                return false;
            }
            setCooldown(player.uuid(), type);
            onSuccess.accept(target);
            return true;
        }

        PENDING_WARMUPS.put(
                player.uuid(),
                new PendingWarmup(
                        player.uuid(),
                        type,
                        targetSupplier,
                        addToTeleportHistory,
                        onSuccess,
                        player.location(),
                        player.health(),
                        currentTick + warmupSeconds * 20L,
                        warmupSeconds
                )
        );
        player.sendMessage(yellow("Teleporting in " + warmupSeconds + "s. Do not move or take damage."));
        player.sendActionBar(yellow("Teleporting in " + warmupSeconds + "s..."));
        return true;
    }

    private static Optional<String> validateTeleportStart(SyrupPlayer player, TeleportType type) {
        if (!player.isOnline()) {
            return Optional.of("You are offline.");
        }
        if (hasPendingWarmup(player.uuid())) {
            return Optional.of("You already have a teleport in progress.");
        }
        long remaining = getRemainingCooldownSeconds(player.uuid(), type);
        if (remaining > 0) {
            return Optional.of("You must wait " + remaining + "s before using " + type.label() + " again.");
        }
        return checkDimension(type, player.location().dimension(), true);
    }

    /** Sends a TPA or TPA-Here request after checking dimension and cooldown restrictions. */
    public static int teleportRequest(
            SyrupCommandSource source,
            SyrupPlayer sender,
            String destinationPlayerName,
            boolean isTpaHere
    ) {
        Optional<SyrupPlayer> maybeReceiver = sender.server().player(destinationPlayerName);
        if (maybeReceiver.isEmpty()) {
            source.sendFailure(Component.text("Unable to Send Teleport Request"));
            return 0;
        }
        SyrupPlayer receiver = maybeReceiver.get();
        if (receiver.uuid().equals(sender.uuid())) {
            source.sendFailure(Component.text("You are already where you are...??"));
            return 0;
        }

        SyrupPlayer mover = isTpaHere ? receiver : sender;
        SyrupPlayer anchor = isTpaHere ? sender : receiver;
        Optional<String> blocked = checkOriginAndAnchor(mover, anchor);
        if (blocked.isPresent()) {
            source.sendFailure(Component.text(blocked.get()));
            return 0;
        }
        if (hasPendingWarmup(mover.uuid())) {
            source.sendFailure(Component.text(
                    mover == sender ? "You already have a teleport in progress."
                            : mover.name() + " already has a teleport in progress."));
            return 0;
        }
        long remaining = getRemainingCooldownSeconds(mover.uuid(), TeleportType.TPA);
        if (remaining > 0) {
            source.sendFailure(Component.text(
                    mover == sender ? "You must wait " + remaining + "s before using /tpa again."
                            : mover.name() + " must wait " + remaining + "s before another TPA teleport."));
            return 0;
        }

        TELEPORT_APPROVAL_REQUESTS.put(
                sender.uuid(),
                new TeleportRequest(
                        receiver.uuid(),
                        sender,
                        currentTick + SyrupEssentialsConfig.get().teleportation().tpa().requestTimeoutSeconds() * 20L,
                        isTpaHere
                )
        );
        receiver.sendMessage(createTeleportRequestMessage(sender, receiver, isTpaHere));
        return 1;
    }

    private static Component createTeleportRequestMessage(
            SyrupPlayer sender,
            SyrupPlayer receiver,
            boolean isTpaHere
    ) {
        String senderName = plainText(sender.displayName());
        String receiverName = plainText(receiver.displayName());

        Component header;
        if (isTpaHere) {
            header = white("Teleport-Here request: ")
                    .append(white("[ "))
                    .append(aqua(receiverName))
                    .append(white(" ➤ "))
                    .append(aqua(senderName))
                    .append(white(" ]"));
        } else {
            header = white("Teleport request: ")
                    .append(white("[ "))
                    .append(aqua(senderName))
                    .append(white(" ➤ "))
                    .append(aqua(receiverName))
                    .append(white(" ]"));
        }

        return header
                .append(white("\n Select an option: "))
                .append(actionButton("Accept ✔", NamedTextColor.GREEN, "tpaccept " + sender.uuid(),
                        "Accept teleport request"))
                .append(white(" | "))
                .append(actionButton("Deny ✘", NamedTextColor.RED, "tpdeny " + sender.uuid(),
                        "Deny teleport request"));
    }

    private static Component actionButton(String label, NamedTextColor color, String command, String hover) {
        return Component.text(label)
                .color(color)
                .decoration(TextDecoration.BOLD, true)
                .clickEvent(ClickEvent.runCommand(CommandUtil.commandPath(command)))
                .hoverEvent(HoverEvent.showText(Component.text(hover)));
    }

    public static int tpaRequest(SyrupCommandSource source, SyrupPlayer sender, String targetName) {
        return teleportRequest(source, sender, targetName, false);
    }

    public static int tpaHereRequest(SyrupCommandSource source, SyrupPlayer sender, String targetName) {
        return teleportRequest(source, sender, targetName, true);
    }

    public static int approveTeleportRequest(SyrupPlayer receiver) {
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.uuid()))
                        .findFirst();
        return processTeleportRequestApproval(receiver, possibleTeleportRequest);
    }

    /** Approves the pending request from {@code target}. A null target means the name was not found. */
    public static int approveTeleportRequestPlayer(SyrupPlayer receiver, SyrupPlayer target) {
        if (target == null) {
            receiver.sendMessage(Component.text("Teleport Request Has Expired"));
            return 0;
        }
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.uuid())
                                && tr.getSenderPlayer().uuid().equals(target.uuid()))
                        .findFirst();
        return processTeleportRequestApproval(receiver, possibleTeleportRequest);
    }

    private static int processTeleportRequestApproval(
            SyrupPlayer receiver,
            Optional<TeleportRequest> possibleTeleportRequest
    ) {
        if (possibleTeleportRequest.isEmpty()) {
            receiver.sendMessage(Component.text("Teleport Request Has Expired"));
            return 0;
        }

        TeleportRequest request = possibleTeleportRequest.get();
        SyrupServer server = receiver.server();
        Optional<SyrupPlayer> maybeSender = server.player(request.getSenderPlayer().uuid())
                .filter(SyrupPlayer::isOnline);
        if (maybeSender.isEmpty()) {
            TELEPORT_APPROVAL_REQUESTS.remove(request.getSenderPlayer().uuid());
            receiver.sendMessage(Component.text("Teleport Request Has Expired"));
            return 0;
        }
        SyrupPlayer sender = maybeSender.get();

        boolean tpaHere = request.isTpaHere();
        SyrupPlayer mover = tpaHere ? receiver : sender;
        SyrupPlayer anchor = tpaHere ? sender : receiver;
        UUID anchorId = anchor.uuid();

        Optional<String> preflight = validateTeleportStart(mover, TeleportType.TPA);
        if (preflight.isPresent()) {
            receiver.sendMessage(red(preflight.get()));
            return 0;
        }
        Optional<String> blocked = checkOriginAndAnchor(mover, anchor);
        if (blocked.isPresent()) {
            receiver.sendMessage(red(blocked.get()));
            return 0;
        }

        TELEPORT_APPROVAL_REQUESTS.remove(sender.uuid());
        sendApprovalMessages(receiver, sender, tpaHere);
        boolean scheduled = scheduleTeleport(
                mover,
                TeleportType.TPA,
                () -> server.player(anchorId)
                        .filter(SyrupPlayer::isOnline)
                        .map(SyrupPlayer::location),
                true,
                target -> { }
        );
        return scheduled ? 1 : 0;
    }

    private static void sendApprovalMessages(SyrupPlayer receiver, SyrupPlayer sender, boolean tpaHere) {
        if (!tpaHere) {
            sender.sendMessage(Component.text("Teleport Request Approved, Teleporting.."));
            receiver.sendMessage(Component.text(
                    "Teleport Request Approved, Teleporting " + plainText(sender.displayName()) + " to you.."
            ));
        } else {
            sender.sendMessage(Component.text(
                    plainText(receiver.displayName()) + " approved your request. Teleporting them to you.."
            ));
            receiver.sendMessage(Component.text(
                    "Teleport Request Approved, Teleporting you to " + plainText(sender.displayName()) + ".."
            ));
        }
    }

    public static int denyTeleportRequest(SyrupPlayer receiver) {
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.uuid()))
                        .findFirst();
        return processTeleportRequestDenial(receiver, possibleTeleportRequest);
    }

    /** Denies the pending request from {@code target}. A null target means the name was not found. */
    public static int denyTeleportRequestPlayer(SyrupPlayer receiver, SyrupPlayer target) {
        if (target == null) {
            receiver.sendMessage(Component.text("No currently pending teleports found."));
            return 0;
        }
        Optional<TeleportRequest> possibleTeleportRequest =
                TELEPORT_APPROVAL_REQUESTS.values()
                        .stream()
                        .filter(tr -> tr.getReceiverPlayerUUID().equals(receiver.uuid())
                                && tr.getSenderPlayer().uuid().equals(target.uuid()))
                        .findFirst();
        return processTeleportRequestDenial(receiver, possibleTeleportRequest);
    }

    private static int processTeleportRequestDenial(
            SyrupPlayer receiver,
            Optional<TeleportRequest> possibleTeleportRequest
    ) {
        if (possibleTeleportRequest.isPresent()) {
            TeleportRequest request = possibleTeleportRequest.get();
            Optional<SyrupPlayer> sender = receiver.server().player(request.getSenderPlayer().uuid());
            sender.ifPresent(player -> player.sendMessage(Component.text("Teleport Request Denied.")));
            receiver.sendMessage(Component.text("Teleport Request Denied."));
            TELEPORT_APPROVAL_REQUESTS.remove(request.getSenderPlayer().uuid());
            return 1;
        }
        receiver.sendMessage(Component.text("No currently pending teleports found."));
        return 0;
    }

    /**
     * Moves {@code player} to {@code target}. When {@code addToTeleportHistory} is set, the location
     * before the move is added to {@code /back} history unless {@code back.only_on_death} is set.
     */
    public static boolean teleportPlayer(SyrupLocation target, SyrupPlayer player, boolean addToTeleportHistory) {
        if (!player.isOnline()) {
            return false;
        }
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        SyrupEssentialsConfig.Back back = SyrupEssentialsConfig.get().teleportation().back();
        boolean recordHistory = addToTeleportHistory && !back.onlyOnDeath();
        int maxHistory = back.maxHistory();
        List<SyrupLocation> previousHistory = recordHistory ? data.copyTeleportHistory() : null;
        if (recordHistory) {
            data.addTeleportHistory(player.location(), maxHistory);
        }
        SyrupTeleportResult result = player.teleport(target);
        if (result == SyrupTeleportResult.PLAYER_OFFLINE && recordHistory) {
            data.restoreTeleportHistory(previousHistory);
        }
        return result == SyrupTeleportResult.SUCCESS;
    }

    /** Advances request timeouts and pending warmup countdowns once per server tick. */
    public void onServerTick(SyrupServer server) {
        currentTick++;

        TELEPORT_APPROVAL_REQUESTS.entrySet().removeIf(entry -> {
            if (currentTick >= entry.getValue().getExpiresAtTick()) {
                server.player(entry.getKey())
                        .ifPresent(sender -> sender.sendMessage(Component.text("Teleport Request Timed Out.")));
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

    private static void tickWarmup(SyrupServer server, PendingWarmup warmup) {
        SyrupPlayer player = server.player(warmup.playerId).orElse(null);
        if (player == null || !player.isOnline() || !player.isAlive()) {
            PENDING_WARMUPS.remove(warmup.playerId);
            return;
        }
        SyrupLocation now = player.location();
        if (!now.dimension().equals(warmup.startDimension)) {
            cancelWarmupWithMessage(player, "Teleport cancelled.");
            return;
        }

        SyrupEssentialsConfig.Warmup cfg = SyrupEssentialsConfig.get().teleportation().warmup();
        if (cfg.cancelOnMove()) {
            double maxDist = Math.max(0.0, cfg.maxMoveDistance());
            double dx = now.x() - warmup.startX;
            double dy = now.y() - warmup.startY;
            double dz = now.z() - warmup.startZ;
            if (dx * dx + dy * dy + dz * dz > maxDist * maxDist) {
                cancelWarmupWithMessage(player, "Teleport cancelled because you moved.");
                return;
            }
        }
        if (cfg.cancelOnDamage()) {
            if (player.isRecentlyHurt() || player.health() < warmup.lastHealth) {
                cancelWarmupWithMessage(player, "Teleport cancelled because you took damage.");
                return;
            }
            warmup.lastHealth = Math.max(warmup.lastHealth, player.health());
        }

        if (currentTick < warmup.executeAtTick) {
            int remaining = (int) Math.ceil((warmup.executeAtTick - currentTick) / 20.0);
            if (remaining > 0 && remaining < warmup.lastSecondsDisplayed) {
                warmup.lastSecondsDisplayed = remaining;
                player.sendActionBar(yellow("Teleporting in " + remaining + "s..."));
            }
            return;
        }

        PENDING_WARMUPS.remove(warmup.playerId);
        Optional<SyrupLocation> maybeTarget = warmup.targetSupplier.get();
        if (maybeTarget.isEmpty()) {
            player.sendMessage(red("Teleport cancelled: destination is no longer available."));
            return;
        }
        SyrupLocation target = maybeTarget.get();
        Optional<String> dimensionError = checkOriginAndDestination(player, warmup.type, target.dimension());
        if (dimensionError.isPresent()) {
            player.sendMessage(red(dimensionError.get()));
            return;
        }
        try {
            if (teleportPlayer(target, player, warmup.addToTeleportHistory)) {
                setCooldown(player.uuid(), warmup.type);
                warmup.onSuccess.accept(target);
            }
        } catch (Exception e) {
            LOGGER.error("Error executing warmup teleport for {}", player.name(), e);
        }
    }

    private static void cancelWarmupWithMessage(SyrupPlayer player, String reason) {
        PENDING_WARMUPS.remove(player.uuid());
        Component message = red(reason);
        player.sendMessage(message);
        player.sendActionBar(message);
    }

    public void flush() {
        TELEPORT_APPROVAL_REQUESTS.clear();
        COOLDOWNS.clear();
        PENDING_WARMUPS.clear();
        currentTick = 0;
    }

    private static void sendFailure(SyrupPlayer player, String message) {
        player.sendMessage(red(message));
    }

    private static Component white(String text) {
        return Component.text(text, NamedTextColor.WHITE);
    }

    private static Component aqua(String text) {
        return Component.text(text, NamedTextColor.AQUA);
    }

    private static Component yellow(String text) {
        return Component.text(text, NamedTextColor.YELLOW);
    }

    private static Component red(String text) {
        return Component.text(text, NamedTextColor.RED);
    }

    /** Returns the text of a plain component tree. Used for names in messages. */
    private static String plainText(Component component) {
        StringBuilder out = new StringBuilder();
        appendPlainText(component, out);
        return out.toString();
    }

    private static void appendPlainText(Component component, StringBuilder out) {
        if (component instanceof TextComponent text) {
            out.append(text.content());
        }
        for (Component child : component.children()) {
            appendPlainText(child, out);
        }
    }

    /** Searches for a safe, non-fluid random landing spot inside the configured radius and world border. */
    public static Optional<SyrupLocation> findRandomSafeLocation(SyrupPlayer player) {
        SyrupEssentialsConfig.Rtp rtp = SyrupEssentialsConfig.get().teleportation().rtp();
        int minDistance = Math.min(rtp.minDistance(), rtp.maxDistance());
        int maxDistance = Math.max(rtp.minDistance(), rtp.maxDistance());

        SyrupLocation playerLoc = player.location();
        String dimension = playerLoc.dimension();
        SyrupServer server = player.server();

        double centerX;
        double centerZ;
        if (rtp.centerOnPlayer()) {
            centerX = Math.floor(playerLoc.x());
            centerZ = Math.floor(playerLoc.z());
        } else if ("minecraft:overworld".equals(dimension)) {
            SyrupLocation spawnPos = server.spawnLocation();
            centerX = Math.floor(spawnPos.x());
            centerZ = Math.floor(spawnPos.z());
        } else {
            Optional<SyrupWorldBorder> border = server.worldBorder(dimension);
            if (border.isEmpty()) {
                return Optional.empty();
            }
            centerX = Math.floor(border.get().centerX());
            centerZ = Math.floor(border.get().centerZ());
        }

        return server.findSafeRandomLocation(
                dimension,
                centerX,
                centerZ,
                minDistance,
                maxDistance,
                rtp.maxAttempts(),
                rtp.avoidOceans(),
                playerLoc.yaw(),
                playerLoc.pitch()
        );
    }

    /** Teleports the calling player to the top block at their targeted block, up to the configured max distance. */
    public static int jump(SyrupCommandSource source) {
        SyrupPlayer player = source.player().orElseThrow(() -> new IllegalStateException("Only a player can use this command."));
        double maxDistance = SyrupEssentialsConfig.get().teleportation().jump().maxDistance();
        Optional<SyrupLocation> hit = player.raycastTopBlock(maxDistance);
        if (hit.isEmpty()) {
            player.sendMessage(Component.text("No block in sight."));
            return 0;
        }
        teleportPlayer(hit.get(), player, true);
        player.sendMessage(Component.text("Jumped to targeted block."));
        return 1;
    }
}
