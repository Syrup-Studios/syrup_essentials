package net.syrupstudios.syrupessentials.config;

import net.syrupstudios.syruplibrary.config.ConfigSection;
import net.syrupstudios.syruplibrary.config.ConfigSpec;
import net.syrupstudios.syruplibrary.config.RegisteredConfig;
import net.syrupstudios.syruplibrary.config.RestartRequirement;
import net.syrupstudios.syruplibrary.config.SyrupConfigManager;
import net.syrupstudios.syruplibrary.config.diagnostic.ConfigLoadResult;
import net.syrupstudios.syruplibrary.config.value.ConfigType;
import net.syrupstudios.syruplibrary.config.value.ConfigValue;

import java.nio.file.Path;
import java.util.List;

public final class SyrupEssentialsConfig {
    public static final ConfigSpec SPEC = ConfigSpec.builder("syrup_essentials")
            .header(
                    "Syrup Essentials configuration",
                    "Run /syrupessentials reload to apply settings that do not require a restart."
            )
            .build();

    private static final ConfigValue<Boolean> REGISTER_ALIAS_AS_WELL_AS_NAMESPACE = SPEC.value(
            "register_alias_as_well_as_namespace",
            ConfigType.BOOLEAN,
            false,
            "Keeps short root commands such as /home available while command namespacing is active.\n"
                    + "This setting is ignored when register_to_namespace is false.",
            RestartRequirement.REQUIRED,
            java.util.List.of()
    );
    private static final ConfigValue<Boolean> REGISTER_TO_NAMESPACE = SPEC.value(
            "register_to_namespace",
            ConfigType.BOOLEAN,
            false,
            "Places commands below /syrupessentials to avoid collisions with other mods.",
            RestartRequirement.REQUIRED,
            java.util.List.of()
    );

    private static final ConfigSection TELEPORTATION = SPEC.section(
            "teleportation", "Travel commands and saved-destination settings.");
    private static final ConfigSection MISCELLANEOUS = SPEC.section(
            "miscellaneous", "General player commands.");
    private static final ConfigValue<Boolean> LEADERBOARD_ENABLED = MISCELLANEOUS.bool(
            "leaderboard_enabled", true, "Whether /leaderboard is available.");
    private static final ConfigValue<Boolean> NICKNAME_ENABLED = MISCELLANEOUS.bool(
            "nickname_enabled", true, "Whether /nickname is available.");
    private static final ConfigValue<Integer> NICKNAME_MAX_LENGTH = MISCELLANEOUS.integer(
            "nickname_max_length", 32, 1, 128, "Maximum visible character length allowed for player nicknames.");
    private static final ConfigValue<Boolean> NICKNAME_ALLOW_FORMATTING = MISCELLANEOUS.bool(
            "nickname_allow_formatting", true,
            "Whether /nickname, /nick, and /nicknamefor parse & color, &#RRGGBB hex, and style codes.");
    private static final ConfigValue<Boolean> NICKNAME_ALLOW_OBFUSCATED = MISCELLANEOUS.bool(
            "nickname_allow_obfuscated", false,
            "Whether &k obfuscated formatting is allowed in nicknames when formatting is enabled.");
    private static final ConfigValue<Boolean> NICKNAMEFOR_ENABLED = MISCELLANEOUS.bool(
            "nicknamefor_enabled", true, "Whether /nicknamefor is available.");
    private static final ConfigValue<Boolean> HAT_ENABLED = MISCELLANEOUS.bool(
            "hat_enabled", true, "Whether /hat is available.");
    private static final ConfigValue<Boolean> RECORDING_ENABLED = MISCELLANEOUS.bool(
            "recording_enabled", true, "Whether /recording is available.");
    private static final ConfigValue<Boolean> STREAMING_ENABLED = MISCELLANEOUS.bool(
            "streaming_enabled", true, "Whether /streaming is available.");
    private static final ConfigValue<Boolean> KICKME_ENABLED = MISCELLANEOUS.bool(
            "kickme_enabled", true, "Whether /kickme is available.");
    private static final ConfigSection NEAR = MISCELLANEOUS.section(
            "near", "Controls listing nearby players via /near.");
    private static final ConfigValue<Boolean> NEAR_ENABLED = NEAR.bool(
            "enabled", true, "Whether /near is available.");
    private static final ConfigValue<Integer> NEAR_DEFAULT_RADIUS = NEAR.integer(
            "default_radius", 200, 1, 100000,
            "Default search radius in blocks when /near is run without a radius.");
    private static final ConfigValue<Integer> NEAR_MAX_RADIUS = NEAR.integer(
            "max_radius", 1000, 1, 100000,
            "Maximum search radius in blocks allowed for /near.");
    private static final ConfigSection BACK = TELEPORTATION.section(
            "back", "Controls the location history used by /back.");
    private static final ConfigValue<Boolean> BACK_ENABLED = BACK.bool(
            "enabled", true, "Whether /back is available.");
    private static final ConfigValue<Integer> BACK_MAX = BACK.integer(
            "max", 10, 0, 1000,
            "Number of recent positions retained per player. Set to 0 to disable history storage.");
    private static final ConfigValue<Integer> BACK_COOLDOWN = BACK.integer(
            "cooldown", 0, 0, 604800,
            "Seconds a player must wait between uses of /back. Set to 0 to disable.");
    private static final ConfigValue<Integer> BACK_WARMUP = BACK.integer(
            "warmup", 0, 0, 300,
            "Seconds a player must stand still before /back teleports them. Set to 0 to disable.");
    private static final ConfigValue<Boolean> BACK_SAVE_DEATHS = BACK.bool(
            "save_deaths", true,
            "Whether death locations are saved into /back history.");
    private static final ConfigValue<Boolean> BACK_ONLY_ON_DEATH = BACK.bool(
            "only_on_death", false,
            "If true, only death locations are saved into /back history and teleports are not recorded.");

    private static final ConfigSection HOME = TELEPORTATION.section(
            "home", "Controls destinations owned by individual players.");
    private static final ConfigValue<Boolean> HOME_ENABLED = HOME.bool(
            "enabled", true, "Whether home commands are available.");
    private static final ConfigValue<Integer> HOME_MAX = HOME.integer(
            "max", -1, -1, 10000,
            "Maximum homes per player. Use -1 for no limit.");
    private static final ConfigValue<Integer> HOME_COOLDOWN = HOME.integer(
            "cooldown", 0, 0, 604800,
            "Seconds a player must wait between uses of /home. Set to 0 to disable.");
    private static final ConfigValue<Integer> HOME_WARMUP = HOME.integer(
            "warmup", 0, 0, 300,
            "Seconds a player must stand still before /home teleports them. Set to 0 to disable.");

    private static final ConfigSection JUMP = TELEPORTATION.section(
            "jump", "Controls the operator-only /jump command.");
    private static final ConfigValue<Boolean> JUMP_ENABLED = JUMP.bool(
            "enabled", true, "Whether /jump is available.");
    private static final ConfigValue<Integer> JUMP_MAX_DISTANCE = JUMP.integer(
            "max_distance", 128, 1, 1024,
            "Furthest block distance that /jump may target.");

    private static final ConfigSection SPAWN = TELEPORTATION.section(
            "spawn", "Controls travel to the primary world's spawn point.");
    private static final ConfigValue<Boolean> SPAWN_ENABLED = SPAWN.bool(
            "enabled", true, "Whether /spawn is available.");
    private static final ConfigValue<Integer> SPAWN_COOLDOWN = SPAWN.integer(
            "cooldown", 0, 0, 604800,
            "Seconds a player must wait between uses of /spawn. Set to 0 to disable.");
    private static final ConfigValue<Integer> SPAWN_WARMUP = SPAWN.integer(
            "warmup", 0, 0, 300,
            "Seconds a player must stand still before /spawn teleports them. Set to 0 to disable.");

    private static final ConfigSection TPA = TELEPORTATION.section(
            "tpa", "Controls consent-based teleport requests between online players.");
    private static final ConfigValue<Boolean> TPA_ENABLED = TPA.bool(
            "enabled", true, "Whether TPA request commands are available.");
    private static final ConfigValue<Integer> TPA_REQUEST_TIMEOUT = TPA.integer(
            "request_timeout", 30, 1, 3600,
            "Seconds before an unanswered teleport request expires.");
    private static final ConfigValue<Integer> TPA_COOLDOWN = TPA.integer(
            "cooldown", 0, 0, 604800,
            "Seconds a player must wait between accepted TPA teleports. Set to 0 to disable.");
    private static final ConfigValue<Integer> TPA_WARMUP = TPA.integer(
            "warmup", 0, 0, 300,
            "Seconds the teleporting player must stand still after TPA approval. Set to 0 to disable.");

    private static final ConfigSection TPL = TELEPORTATION.section(
            "tpl", "Controls the operator command for visiting a player's latest recorded position.");
    private static final ConfigValue<Boolean> TPL_ENABLED = TPL.bool(
            "enabled", true, "Whether /teleport_last is available.");

    private static final ConfigSection TPX = TELEPORTATION.section(
            "tpx", "Controls direct operator travel between dimensions.");
    private static final ConfigValue<Boolean> TPX_ENABLED = TPX.bool(
            "enabled", true, "Whether /tpx is available.");

    private static final ConfigSection WARP = TELEPORTATION.section(
            "warp", "Controls shared server destinations managed by warp commands.");
    private static final ConfigValue<Boolean> WARP_ENABLED = WARP.bool(
            "enabled", true, "Whether warp commands are available.");
    private static final ConfigValue<Integer> WARP_COOLDOWN = WARP.integer(
            "cooldown", 0, 0, 604800,
            "Seconds a player must wait between uses of /warp. Set to 0 to disable.");
    private static final ConfigValue<Integer> WARP_WARMUP = WARP.integer(
            "warmup", 0, 0, 300,
            "Seconds a player must stand still before /warp teleports them. Set to 0 to disable.");
    private static final ConfigSection TP_OFFLINE = TELEPORTATION.section(
            "tp_offline", "Controls queuing teleports for offline players.");
    private static final ConfigValue<Boolean> TP_OFFLINE_ENABLED = TP_OFFLINE.bool(
            "enabled", true, "Whether /tp_offline is available.");

    private static final ConfigSection WARMUP = TELEPORTATION.section(
            "warmup", "Controls shared warmup cancellation behavior for teleport commands.");
    private static final ConfigValue<Boolean> WARMUP_CANCEL_ON_MOVE = WARMUP.bool(
            "cancel_on_move", true, "Cancel an active teleport warmup if the player moves.");
    private static final ConfigValue<Boolean> WARMUP_CANCEL_ON_DAMAGE = WARMUP.bool(
            "cancel_on_damage", true, "Cancel an active teleport warmup if the player takes damage.");
    private static final ConfigValue<Double> WARMUP_MAX_MOVE_DISTANCE = WARMUP.doubleValue(
            "max_move_distance", 0.5, "Maximum block distance a player may drift before warmup cancels.");

    private static final ConfigSection RESTRICTIONS = TELEPORTATION.section(
            "restrictions", "Controls dimension restrictions for player teleport commands.");
    private static final ConfigValue<List<String>> BLOCKED_DIMENSIONS = RESTRICTIONS.stringList(
            "blocked_dimensions", List.of(),
            "Dimension IDs (for example \"minecraft:the_end\") where player teleport commands cannot be used from or teleport into.");
    private static final ConfigValue<List<String>> SETHOME_BLOCKED_DIMENSIONS = RESTRICTIONS.stringList(
            "sethome_blocked_dimensions", List.of(),
            "Dimension IDs where players cannot set homes with /sethome.");
    private static final ConfigValue<List<String>> BACK_BLOCKED_DIMENSIONS = RESTRICTIONS.stringList(
            "back_blocked_dimensions", List.of(),
            "Dimension IDs where /back cannot be used from or return into.");

    private static final ConfigSection RTP = TELEPORTATION.section(
            "rtp", "Controls random wilderness teleportation via /rtp.");
    private static final ConfigValue<Boolean> RTP_ENABLED = RTP.bool(
            "enabled", true, "Whether /rtp is available.");
    private static final ConfigValue<Integer> RTP_COOLDOWN = RTP.integer(
            "cooldown", 60, 0, 604800,
            "Seconds a player must wait between uses of /rtp. Set to 0 to disable.");
    private static final ConfigValue<Integer> RTP_WARMUP = RTP.integer(
            "warmup", 0, 0, 300,
            "Seconds a player must stand still before /rtp teleports them. Set to 0 to disable.");
    private static final ConfigValue<Integer> RTP_MIN_DISTANCE = RTP.integer(
            "min_distance", 250, 0, 1000000,
            "Minimum distance in blocks from the center point for /rtp.");
    private static final ConfigValue<Integer> RTP_MAX_DISTANCE = RTP.integer(
            "max_distance", 5000, 1, 1000000,
            "Maximum distance in blocks from the center point for /rtp.");
    private static final ConfigValue<Integer> RTP_MAX_ATTEMPTS = RTP.integer(
            "max_attempts", 25, 1, 200,
            "Maximum random coordinate checks before /rtp gives up.");
    private static final ConfigValue<Boolean> RTP_CENTER_ON_PLAYER = RTP.bool(
            "center_on_player", false,
            "If true, /rtp searches around the player's current position instead of world spawn.");
    private static final ConfigValue<Boolean> RTP_AVOID_OCEANS = RTP.bool(
            "avoid_oceans", true,
            "If true, /rtp skips ocean and deep ocean biomes.");
    private static final ConfigValue<List<String>> RTP_ALLOWED_DIMENSIONS = RTP.stringList(
            "allowed_dimensions", List.of("minecraft:overworld"),
            "Dimension IDs where /rtp is allowed. Leave empty to allow any non-blocked dimension.");
    private static final ConfigValue<List<String>> RTP_BLOCKED_DIMENSIONS = RTP.stringList(
            "blocked_dimensions", List.of(),
            "Dimension IDs where /rtp is blocked.");

    private static final ConfigSection ADMIN = SPEC.section(
            "admin", "Moderation and player maintenance commands.");
    private static final ConfigSection INVSEE = ADMIN.section(
            "invsee", "Controls inspecting and editing another player's inventory.");
    private static final ConfigValue<Boolean> INVSEE_ENABLED = INVSEE.bool(
            "enabled", true, "Whether /invsee is available.");
    private static final ConfigSection HEAL = ADMIN.section(
            "heal", "Controls restoring player health and hunger and clearing fire.");
    private static final ConfigValue<Boolean> HEAL_ENABLED = HEAL.bool(
            "enabled", true, "Whether /heal is available.");
    private static final ConfigSection FEED = ADMIN.section(
            "feed", "Controls restoring player hunger and saturation.");
    private static final ConfigValue<Boolean> FEED_ENABLED = FEED.bool(
            "enabled", true, "Whether /feed is available.");
    private static final ConfigSection EXTINGUISH = ADMIN.section(
            "extinguish", "Controls clearing fire from players.");
    private static final ConfigValue<Boolean> EXTINGUISH_ENABLED = EXTINGUISH.bool(
            "enabled", true, "Whether /extinguish is available.");
    private static final ConfigSection MUTE = ADMIN.section(
            "mute", "Controls muting players from chat and chat commands.");
    private static final ConfigValue<Boolean> MUTE_ENABLED = MUTE.bool(
            "enabled", true, "Whether /mute, /unmute, and /mutelist are available.");
    private static final ConfigValue<List<String>> MUTE_BLOCKED_COMMANDS = MUTE.stringList(
            "blocked_commands",
            List.of("me", "say", "msg", "tell", "w", "teammsg", "tm"),
            "Command names that muted players cannot run.");

    private static final ConfigSection INVENTORY = SPEC.section(
            "inventory", "Portable container and workstation menu commands.");
    private static final ConfigSection CRAFTING = INVENTORY.section(
            "crafting", "Controls opening a virtual crafting table menu.");
    private static final ConfigValue<Boolean> CRAFTING_ENABLED = CRAFTING.bool(
            "enabled", true, "Whether /crafting is available.");
    private static final ConfigSection ANVIL = INVENTORY.section(
            "anvil", "Controls opening a virtual anvil menu.");
    private static final ConfigValue<Boolean> ANVIL_ENABLED = ANVIL.bool(
            "enabled", true, "Whether /anvil is available.");
    private static final ConfigSection SMITHING = INVENTORY.section(
            "smithing", "Controls opening a virtual smithing table menu.");
    private static final ConfigValue<Boolean> SMITHING_ENABLED = SMITHING.bool(
            "enabled", true, "Whether /smithing is available.");
    private static final ConfigSection STONECUTTER = INVENTORY.section(
            "stonecutter", "Controls opening a virtual stonecutter menu.");
    private static final ConfigValue<Boolean> STONECUTTER_ENABLED = STONECUTTER.bool(
            "enabled", true, "Whether /stonecutter is available.");
    private static final ConfigSection GRINDSTONE = INVENTORY.section(
            "grindstone", "Controls opening a virtual grindstone menu.");
    private static final ConfigValue<Boolean> GRINDSTONE_ENABLED = GRINDSTONE.bool(
            "enabled", true, "Whether /grindstone is available.");
    private static final ConfigSection LOOM = INVENTORY.section(
            "loom", "Controls opening a virtual loom menu.");
    private static final ConfigValue<Boolean> LOOM_ENABLED = LOOM.bool(
            "enabled", true, "Whether /loom is available.");
    private static final ConfigSection CARTOGRAPHY = INVENTORY.section(
            "cartography", "Controls opening a virtual cartography table menu.");
    private static final ConfigValue<Boolean> CARTOGRAPHY_ENABLED = CARTOGRAPHY.bool(
            "enabled", true, "Whether /cartography is available.");
    private static final ConfigSection ENDERCHEST = INVENTORY.section(
            "enderchest", "Controls opening personal or another player's ender chest.");
    private static final ConfigValue<Boolean> ENDERCHEST_ENABLED = ENDERCHEST.bool(
            "enabled", true, "Whether /enderchest is available.");
    private static final ConfigSection TRASHCAN = INVENTORY.section(
            "trashcan", "Controls opening the disposable trash container.");
    private static final ConfigValue<Boolean> TRASHCAN_ENABLED = TRASHCAN.bool(
            "enabled", true, "Whether /trashcan is available.");

    private static final ConfigSection ABILITIES = SPEC.section(
            "abilities", "Player flight, invulnerability, and movement speed commands.");
    private static final ConfigSection FLY = ABILITIES.section(
            "fly", "Controls toggling player flight.");
    private static final ConfigValue<Boolean> FLY_ENABLED = FLY.bool(
            "enabled", true, "Whether /fly is available.");
    private static final ConfigSection GOD = ABILITIES.section(
            "god", "Controls toggling player invulnerability.");
    private static final ConfigValue<Boolean> GOD_ENABLED = GOD.bool(
            "enabled", true, "Whether /god is available.");
    private static final ConfigSection SPEED = ABILITIES.section(
            "speed", "Controls adjusting player movement speed.");
    private static final ConfigValue<Boolean> SPEED_ENABLED = SPEED.bool(
            "enabled", true, "Whether /speed is available.");
    private static final ConfigValue<Integer> SPEED_MIN_BOOST_PERCENT = SPEED.integer(
            "min_boost_percent", -100, -100, 0, "Lowest speed boost percentage allowed by /speed.");
    private static final ConfigValue<Integer> SPEED_MAX_BOOST_PERCENT = SPEED.integer(
            "max_boost_percent", 2000, 0, 10000, "Highest speed boost percentage allowed by /speed.");

    private static final ConfigSection PERSISTENCE = SPEC.section(
            "persistence", "Background storage settings for player and world data.");
    private static final ConfigValue<Integer> AUTOSAVE_INTERVAL = PERSISTENCE.integer(
            "autosave_interval", 180, 10, 86400,
            "Seconds between periodic writes of changed data.");

    private static final ConfigSection KITS = SPEC.section(
            "kits", "Controls item kits and starter kits via /kit and /give_me_kit.");
    private static final ConfigValue<Boolean> KITS_ENABLED = KITS.bool(
            "enabled", true, "Whether /kit and /give_me_kit are available.");
    private static final ConfigValue<Boolean> KITS_DROP_EXCESS_ITEMS = KITS.bool(
            "drop_excess_items", true,
            "If true, kit items that do not fit in a player's inventory are dropped at their feet.");
    private static final ConfigValue<Boolean> KITS_REQUIRE_PER_KIT_PERMISSION = KITS.bool(
            "require_per_kit_permission", false,
            "If true, /give_me_kit <name> requires the per-kit permission node syrup_essentials.give_me_kit.<name>.");

    private static final Values VALUES = new Values();
    private static volatile RegisteredConfig registered;

    private SyrupEssentialsConfig() {
    }

    public static synchronized ConfigLoadResult initialize() {
        return initialize(SyrupConfigManager.getInstance());
    }

    static synchronized ConfigLoadResult initialize(SyrupConfigManager manager) {
        if (registered == null) {
            registered = manager.register(SPEC);
            return registered.initialResult();
        }
        return registered.initialResult();
    }

    public static ConfigLoadResult reload() {
        RegisteredConfig handle = registered;
        if (handle == null) {
            return initialize();
        }
        return handle.reload();
    }

    public static RegisteredConfig handle() {
        RegisteredConfig handle = registered;
        if (handle == null) {
            throw new IllegalStateException("Syrup Essentials config has not been initialized");
        }
        return handle;
    }

    public static Values get() {
        return VALUES;
    }

    public static Path getPath() {
        return handle().path();
    }

    public static final class Values {
        private static final Teleportation TELEPORTATION_VALUES = new Teleportation();
        private static final Persistence PERSISTENCE_VALUES = new Persistence();
        private static final Miscellaneous MISCELLANEOUS_VALUES = new Miscellaneous();
        private static final Admin ADMIN_VALUES = new Admin();
        private static final Inventory INVENTORY_VALUES = new Inventory();
        private static final Abilities ABILITIES_VALUES = new Abilities();
        private static final Kits KITS_VALUES = new Kits();

        public boolean registerAliasAsWellAsNamespace() {
            return REGISTER_ALIAS_AS_WELL_AS_NAMESPACE.get();
        }

        public boolean registerToNamespace() {
            return REGISTER_TO_NAMESPACE.get();
        }

        public Teleportation teleportation() {
            return TELEPORTATION_VALUES;
        }

        public Persistence persistence() {
            return PERSISTENCE_VALUES;
        }

        public Miscellaneous miscellaneous() {
            return MISCELLANEOUS_VALUES;
        }

        public Admin admin() {
            return ADMIN_VALUES;
        }

        public Inventory inventory() {
            return INVENTORY_VALUES;
        }

        public Abilities abilities() {
            return ABILITIES_VALUES;
        }

        public Kits kits() {
            return KITS_VALUES;
        }
    }

    public static final class Teleportation {
        private static final Tpa TPA_VALUES = new Tpa();
        private static final Home HOME_VALUES = new Home();
        private static final TeleportCommandSettings WARP_VALUES =
                new TeleportCommandSettings(WARP_ENABLED, WARP_COOLDOWN, WARP_WARMUP);
        private static final Back BACK_VALUES = new Back();
        private static final TeleportCommandSettings SPAWN_VALUES =
                new TeleportCommandSettings(SPAWN_ENABLED, SPAWN_COOLDOWN, SPAWN_WARMUP);
        private static final Toggle TPL_VALUES = new Toggle(TPL_ENABLED);
        private static final Toggle TPX_VALUES = new Toggle(TPX_ENABLED);
        private static final Jump JUMP_VALUES = new Jump();
        private static final Toggle TP_OFFLINE_VALUES = new Toggle(TP_OFFLINE_ENABLED);
        private static final Warmup WARMUP_VALUES = new Warmup();
        private static final Restrictions RESTRICTIONS_VALUES = new Restrictions();
        private static final Rtp RTP_VALUES = new Rtp();

        public Tpa tpa() { return TPA_VALUES; }
        public Home home() { return HOME_VALUES; }
        public TeleportCommandSettings warp() { return WARP_VALUES; }
        public Back back() { return BACK_VALUES; }
        public TeleportCommandSettings spawn() { return SPAWN_VALUES; }
        public Toggle teleportLast() { return TPL_VALUES; }
        public Toggle tpx() { return TPX_VALUES; }
        public Jump jump() { return JUMP_VALUES; }
        public Toggle tpOffline() { return TP_OFFLINE_VALUES; }
        public Warmup warmup() { return WARMUP_VALUES; }
        public Restrictions restrictions() { return RESTRICTIONS_VALUES; }
        public Rtp rtp() { return RTP_VALUES; }
    }

    public static class Toggle {
        private final ConfigValue<Boolean> value;

        private Toggle(ConfigValue<Boolean> value) {
            this.value = value;
        }

        public boolean enabled() { return value.get(); }
    }

    public static class TeleportCommandSettings extends Toggle {
        private final ConfigValue<Integer> cooldown;
        private final ConfigValue<Integer> warmup;

        private TeleportCommandSettings(
                ConfigValue<Boolean> enabled,
                ConfigValue<Integer> cooldown,
                ConfigValue<Integer> warmup
        ) {
            super(enabled);
            this.cooldown = cooldown;
            this.warmup = warmup;
        }

        public int cooldownSeconds() { return cooldown.get(); }
        public int warmupSeconds() { return warmup.get(); }
    }

    public static final class Tpa extends TeleportCommandSettings {
        private Tpa() { super(TPA_ENABLED, TPA_COOLDOWN, TPA_WARMUP); }
        public int requestTimeoutSeconds() { return TPA_REQUEST_TIMEOUT.get(); }
    }

    public static final class Home extends TeleportCommandSettings {
        private Home() { super(HOME_ENABLED, HOME_COOLDOWN, HOME_WARMUP); }
        public int maxHomes() { return HOME_MAX.get(); }
    }

    public static final class Back extends TeleportCommandSettings {
        private Back() { super(BACK_ENABLED, BACK_COOLDOWN, BACK_WARMUP); }
        public int maxHistory() { return BACK_MAX.get(); }
        public boolean saveDeaths() { return BACK_SAVE_DEATHS.get(); }
        public boolean onlyOnDeath() { return BACK_ONLY_ON_DEATH.get(); }
    }

    public static final class Warmup {
        public boolean cancelOnMove() { return WARMUP_CANCEL_ON_MOVE.get(); }
        public boolean cancelOnDamage() { return WARMUP_CANCEL_ON_DAMAGE.get(); }
        public double maxMoveDistance() { return WARMUP_MAX_MOVE_DISTANCE.get(); }
    }

    public static final class Restrictions {
        public List<String> blockedDimensions() { return BLOCKED_DIMENSIONS.get(); }
        public List<String> sethomeBlockedDimensions() { return SETHOME_BLOCKED_DIMENSIONS.get(); }
        public List<String> backBlockedDimensions() { return BACK_BLOCKED_DIMENSIONS.get(); }
    }

    public static final class Rtp extends TeleportCommandSettings {
        private Rtp() { super(RTP_ENABLED, RTP_COOLDOWN, RTP_WARMUP); }
        public int minDistance() { return RTP_MIN_DISTANCE.get(); }
        public int maxDistance() { return RTP_MAX_DISTANCE.get(); }
        public int maxAttempts() { return RTP_MAX_ATTEMPTS.get(); }
        public boolean centerOnPlayer() { return RTP_CENTER_ON_PLAYER.get(); }
        public boolean avoidOceans() { return RTP_AVOID_OCEANS.get(); }
        public List<String> allowedDimensions() { return RTP_ALLOWED_DIMENSIONS.get(); }
        public List<String> blockedDimensions() { return RTP_BLOCKED_DIMENSIONS.get(); }
    }

    public static final class Jump extends Toggle {
        private Jump() { super(JUMP_ENABLED); }
        public int maxDistance() { return JUMP_MAX_DISTANCE.get(); }
    }

    public static final class Persistence {
        public int autosaveIntervalSeconds() { return AUTOSAVE_INTERVAL.get(); }
        public long autosaveIntervalTicks() { return AUTOSAVE_INTERVAL.get() * 20L; }
    }

    public static final class Miscellaneous {
        private static final Near NEAR_VALUES = new Near();

        public boolean leaderboardEnabled() { return LEADERBOARD_ENABLED.get(); }
        public boolean nicknameEnabled() { return NICKNAME_ENABLED.get(); }
        public int nicknameMaxLength() { return NICKNAME_MAX_LENGTH.get(); }
        public boolean nicknameAllowFormatting() { return NICKNAME_ALLOW_FORMATTING.get(); }
        public boolean nicknameAllowObfuscated() { return NICKNAME_ALLOW_OBFUSCATED.get(); }
        public boolean nicknameforEnabled() { return NICKNAMEFOR_ENABLED.get(); }
        public boolean hatEnabled() { return HAT_ENABLED.get(); }
        public boolean recordingEnabled() { return RECORDING_ENABLED.get(); }
        public boolean streamingEnabled() { return STREAMING_ENABLED.get(); }
        public boolean kickmeEnabled() { return KICKME_ENABLED.get(); }
        public Near near() { return NEAR_VALUES; }
    }

    public static final class Near extends Toggle {
        private Near() { super(NEAR_ENABLED); }
        public int defaultRadius() { return NEAR_DEFAULT_RADIUS.get(); }
        public int maxRadius() { return NEAR_MAX_RADIUS.get(); }
    }

    public static final class Admin {
        private static final Toggle INVSEE_VALUES = new Toggle(INVSEE_ENABLED);
        private static final Toggle HEAL_VALUES = new Toggle(HEAL_ENABLED);
        private static final Toggle FEED_VALUES = new Toggle(FEED_ENABLED);
        private static final Toggle EXTINGUISH_VALUES = new Toggle(EXTINGUISH_ENABLED);
        private static final Mute MUTE_VALUES = new Mute();

        public Toggle invsee() { return INVSEE_VALUES; }
        public Toggle heal() { return HEAL_VALUES; }
        public Toggle feed() { return FEED_VALUES; }
        public Toggle extinguish() { return EXTINGUISH_VALUES; }
        public Mute mute() { return MUTE_VALUES; }
    }

    public static final class Mute extends Toggle {
        private Mute() { super(MUTE_ENABLED); }
        public List<String> blockedCommands() { return MUTE_BLOCKED_COMMANDS.get(); }
    }

    public static final class Inventory {
        private static final Toggle CRAFTING_VALUES = new Toggle(CRAFTING_ENABLED);
        private static final Toggle ANVIL_VALUES = new Toggle(ANVIL_ENABLED);
        private static final Toggle SMITHING_VALUES = new Toggle(SMITHING_ENABLED);
        private static final Toggle STONECUTTER_VALUES = new Toggle(STONECUTTER_ENABLED);
        private static final Toggle GRINDSTONE_VALUES = new Toggle(GRINDSTONE_ENABLED);
        private static final Toggle LOOM_VALUES = new Toggle(LOOM_ENABLED);
        private static final Toggle CARTOGRAPHY_VALUES = new Toggle(CARTOGRAPHY_ENABLED);
        private static final Toggle ENDERCHEST_VALUES = new Toggle(ENDERCHEST_ENABLED);
        private static final Toggle TRASHCAN_VALUES = new Toggle(TRASHCAN_ENABLED);

        public Toggle crafting() { return CRAFTING_VALUES; }
        public Toggle anvil() { return ANVIL_VALUES; }
        public Toggle smithing() { return SMITHING_VALUES; }
        public Toggle stonecutter() { return STONECUTTER_VALUES; }
        public Toggle grindstone() { return GRINDSTONE_VALUES; }
        public Toggle loom() { return LOOM_VALUES; }
        public Toggle cartography() { return CARTOGRAPHY_VALUES; }
        public Toggle enderchest() { return ENDERCHEST_VALUES; }
        public Toggle trashcan() { return TRASHCAN_VALUES; }
    }

    public static final class Abilities {
        private static final Toggle FLY_VALUES = new Toggle(FLY_ENABLED);
        private static final Toggle GOD_VALUES = new Toggle(GOD_ENABLED);
        private static final Speed SPEED_VALUES = new Speed();

        public Toggle fly() { return FLY_VALUES; }
        public Toggle god() { return GOD_VALUES; }
        public Speed speed() { return SPEED_VALUES; }
    }

    public static final class Speed extends Toggle {
        private Speed() { super(SPEED_ENABLED); }
        public int minBoostPercent() { return SPEED_MIN_BOOST_PERCENT.get(); }
        public int maxBoostPercent() { return SPEED_MAX_BOOST_PERCENT.get(); }
    }

    public static final class Kits extends Toggle {
        private Kits() { super(KITS_ENABLED); }
        public boolean dropExcessItems() { return KITS_DROP_EXCESS_ITEMS.get(); }
        public boolean requirePerKitPermission() { return KITS_REQUIRE_PER_KIT_PERMISSION.get(); }
    }
}
