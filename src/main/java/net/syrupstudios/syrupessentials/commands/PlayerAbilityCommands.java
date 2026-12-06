package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;
import net.syrupstudios.syruplibrary.api.command.SyrupArguments;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandBuilders;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.api.entity.SyrupPlayer;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

public final class PlayerAbilityCommands {
    private static final String SPEED_MODIFIER_KEY = "syrup_essentials:speed";
    private static final UUID LEGACY_SPEED_MODIFIER_ID = UUID.fromString("537d3a0a-67f4-4caf-96f0-47d4ae991841");

    private PlayerAbilityCommands() {
    }

    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("fly", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().fly().enabled(),
                command -> command.executes(PlayerAbilityCommands::toggleSelfFlight)
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(PlayerAbilityCommands::toggleTargetFlight)));
        registrar.command("god", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().god().enabled(),
                command -> command.executes(PlayerAbilityCommands::toggleSelfGod)
                        .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                .executes(PlayerAbilityCommands::toggleTargetGod)));
        registrar.command("speed", SyrupCommandRegistrar.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().speed().enabled(),
                command -> command.executes(PlayerAbilityCommands::showSelfSpeed)
                        .then(SyrupCommandBuilders.argument("boost_percent", IntegerArgumentType.integer(-100, 10000))
                                .executes(PlayerAbilityCommands::setSelfSpeed)
                                .then(SyrupCommandBuilders.argument("player", SyrupArguments.player())
                                        .executes(PlayerAbilityCommands::setTargetSpeed))));
    }

    private static int toggleSelfFlight(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> toggleFlight(context, target)).orElse(0);
    }

    private static int toggleTargetFlight(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return toggleFlight(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int toggleFlight(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setCanFly(!data.isCanFly());
        data.triggerUpdate();
        applyFlight(player, data.isCanFly());
        context.getSource().sendSuccess(
                Component.text("Flight " + (data.isCanFly() ? "enabled" : "disabled") + " for " + player.name() + "."),
                true);
        return 1;
    }

    private static int toggleSelfGod(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> toggleGod(context, target)).orElse(0);
    }

    private static int toggleTargetGod(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return toggleGod(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int toggleGod(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setGodmode(!data.isGodmode());
        data.triggerUpdate();
        applyGodmode(player, data.isGodmode());
        context.getSource().sendSuccess(
                Component.text("God mode " + (data.isGodmode() ? "enabled" : "disabled") + " for " + player.name() + "."),
                true);
        return 1;
    }

    private static int setSelfSpeed(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> setSpeed(context, target)).orElse(0);
    }

    private static int setTargetSpeed(CommandContext<SyrupCommandSource> context) throws CommandSyntaxException {
        return setSpeed(context, SyrupArguments.getPlayer(context, "player"));
    }

    private static int setSpeed(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        int percent = IntegerArgumentType.getInteger(context, "boost_percent");
        int minPercent = SyrupEssentialsConfig.get().abilities().speed().minBoostPercent();
        int maxPercent = SyrupEssentialsConfig.get().abilities().speed().maxBoostPercent();
        if (percent < minPercent || percent > maxPercent) {
            context.getSource().sendFailure(Component.text(
                    "Speed boost must be between " + minPercent + "% and " + maxPercent + "%."));
            return 0;
        }
        boolean updated = player.setSpeedBoostPercent(SPEED_MODIFIER_KEY, LEGACY_SPEED_MODIFIER_ID, percent);
        if (!updated) {
            context.getSource().sendFailure(Component.text("Movement speed is unavailable for " + player.name() + "."));
            return 0;
        }
        context.getSource().sendSuccess(
                Component.text("Set " + player.name() + " speed boost to " + percent + "%."),
                true);
        return 1;
    }

    private static int showSelfSpeed(CommandContext<SyrupCommandSource> context) {
        Optional<SyrupPlayer> player = requirePlayer(context.getSource());
        return player.map(target -> showSpeed(context, target)).orElse(0);
    }

    private static int showSpeed(CommandContext<SyrupCommandSource> context, SyrupPlayer player) {
        OptionalDouble boost = player.speedBoostPercent(SPEED_MODIFIER_KEY, LEGACY_SPEED_MODIFIER_ID);
        if (boost.isEmpty()) {
            context.getSource().sendFailure(Component.text("Movement speed is unavailable for " + player.name() + "."));
            return 0;
        }
        int percent = (int) Math.round(boost.getAsDouble());
        context.getSource().sendSuccess(
                Component.text(player.name() + " speed boost: " + percent + "%."),
                false);
        return 1;
    }

    private static Optional<SyrupPlayer> requirePlayer(SyrupCommandSource source) {
        Optional<SyrupPlayer> player = source.player();
        if (player.isEmpty()) {
            source.sendFailure(Component.text("Only a player can use this command."));
        }
        return player;
    }

    public static void applySavedAbilities(SyrupPlayer player, PlayerData data) {
        applyFlight(player, SyrupEssentialsConfig.get().abilities().fly().enabled() && data.isCanFly());
        applyGodmode(player, SyrupEssentialsConfig.get().abilities().god().enabled() && data.isGodmode());
    }

    private static void applyFlight(SyrupPlayer player, boolean enabled) {
        player.setCanFly(enabled || player.isCreativeOrSpectator());
    }

    private static void applyGodmode(SyrupPlayer player, boolean enabled) {
        player.setInvulnerable(enabled || player.isCreativeOrSpectator());
    }
}
