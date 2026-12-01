package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
//? if >=1.21.11 {
/*import net.minecraft.resources.Identifier;
*///?} else if >=1.21.1 {
/*import net.minecraft.resources.ResourceLocation;
*///?} else {
import java.util.UUID;
//?}
import net.syrupstudios.syruplibrary.command.SyrupCommands;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syrupessentials.data.PlayerData;
import net.syrupstudios.syrupessentials.util.DataManager;

public final class PlayerAbilityCommands {
    //? if >=1.21.11 {
    /*private static final Identifier SPEED_MODIFIER_ID = Identifier.fromNamespaceAndPath("syrup_essentials", "speed");
    *///?} else if >=1.21.1 {
    /*private static final ResourceLocation SPEED_MODIFIER_ID = ResourceLocation.fromNamespaceAndPath("syrup_essentials", "speed");
    *///?} else {
    private static final UUID SPEED_MODIFIER_ID = UUID.fromString("537d3a0a-67f4-4caf-96f0-47d4ae991841");
    //?}

    private PlayerAbilityCommands() {
    }

    public static void register(SyrupCommands.Registrar registrar) {
        registrar.command("fly", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().fly().enabled(),
                command -> command.executes(context -> toggleFlight(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> toggleFlight(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("god", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().god().enabled(),
                command -> command.executes(context -> toggleGod(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> toggleGod(context, EntityArgument.getPlayer(context, "player")))));
        registrar.command("speed", SyrupCommands.Access.GAME_MASTERS,
                source -> SyrupEssentialsConfig.get().abilities().speed().enabled(),
                command -> command.executes(context -> showSpeed(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("boost_percent", com.mojang.brigadier.arguments.IntegerArgumentType.integer(-100, 10000))
                        .executes(context -> setSpeed(context, context.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(context -> setSpeed(context, EntityArgument.getPlayer(context, "player"))))));
    }

    private static int toggleFlight(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setCanFly(!data.isCanFly());
        data.triggerUpdate();
        applyFlight(player, data.isCanFly());
        context.getSource().sendSuccess(() -> Component.literal("Flight " + (data.isCanFly() ? "enabled" : "disabled") + " for " + player.getName().getString() + "."), true);
        return 1;
    }

    private static int toggleGod(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        PlayerData data = DataManager.getOrCreatePlayer(player).orElseThrow();
        data.setGodmode(!data.isGodmode());
        data.triggerUpdate();
        applyGodmode(player, data.isGodmode());
        context.getSource().sendSuccess(() -> Component.literal("God mode " + (data.isGodmode() ? "enabled" : "disabled") + " for " + player.getName().getString() + "."), true);
        return 1;
    }

    private static int setSpeed(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        int percent = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(context, "boost_percent");
        int minPercent = SyrupEssentialsConfig.get().abilities().speed().minBoostPercent();
        int maxPercent = SyrupEssentialsConfig.get().abilities().speed().maxBoostPercent();
        if (percent < minPercent || percent > maxPercent) {
            context.getSource().sendFailure(Component.literal(
                    "Speed boost must be between " + minPercent + "% and " + maxPercent + "%."));
            return 0;
        }
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute == null) {
            context.getSource().sendFailure(Component.literal("Movement speed is unavailable for " + player.getName().getString() + "."));
            return 0;
        }
        //? if >=1.21.1 {
        /*attribute.removeModifier(SPEED_MODIFIER_ID);
        if (percent != 0) {
            attribute.addPermanentModifier(new AttributeModifier(SPEED_MODIFIER_ID, percent / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        *///?} else {
        attribute.removeModifier(SPEED_MODIFIER_ID);
        if (percent != 0) {
            attribute.addPermanentModifier(new AttributeModifier(SPEED_MODIFIER_ID, "syrup_essentials.speed", percent / 100.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        //?}
        context.getSource().sendSuccess(() -> Component.literal("Set " + player.getName().getString() + " speed boost to " + percent + "%."), true);
        return 1;
    }

    private static int showSpeed(CommandContext<CommandSourceStack> context, ServerPlayer player) {
        var attribute = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (attribute == null) {
            context.getSource().sendFailure(Component.literal("Movement speed is unavailable for " + player.getName().getString() + "."));
            return 0;
        }
        //? if >=1.21.1 {
        /*AttributeModifier modifier = attribute.getModifier(SPEED_MODIFIER_ID);
        double amount = modifier == null ? 0 : modifier.amount();
        *///?} else {
        AttributeModifier modifier = attribute.getModifier(SPEED_MODIFIER_ID);
        double amount = modifier == null ? 0 : modifier.getAmount();
        //?}
        int percent = (int) Math.round(amount * 100);
        context.getSource().sendSuccess(() -> Component.literal(player.getName().getString() + " speed boost: " + percent + "%."), false);
        return 1;
    }

    public static void applySavedAbilities(ServerPlayer player, PlayerData data) {
        applyFlight(player, SyrupEssentialsConfig.get().abilities().fly().enabled() && data.isCanFly());
        applyGodmode(player, SyrupEssentialsConfig.get().abilities().god().enabled() && data.isGodmode());
    }

    private static void applyFlight(ServerPlayer player, boolean enabled) {
        boolean vanillaFlight = player.gameMode.getGameModeForPlayer() == GameType.CREATIVE
                || player.gameMode.getGameModeForPlayer() == GameType.SPECTATOR;
        player.getAbilities().mayfly = enabled || vanillaFlight;
        if (!player.getAbilities().mayfly) {
            player.getAbilities().flying = false;
        }
        player.onUpdateAbilities();
    }

    private static void applyGodmode(ServerPlayer player, boolean enabled) {
        GameType gameType = player.gameMode.getGameModeForPlayer();
        player.getAbilities().invulnerable = enabled || gameType == GameType.CREATIVE || gameType == GameType.SPECTATOR;
        player.onUpdateAbilities();
    }
}
