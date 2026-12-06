package net.syrupstudios.syrupessentials.commands;

import com.mojang.brigadier.context.CommandContext;
import net.syrupstudios.syrupessentials.config.SyrupEssentialsConfig;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandRegistrar;
import net.syrupstudios.syruplibrary.api.command.SyrupCommandSource;
import net.syrupstudios.syruplibrary.config.diagnostic.ConfigIssue;
import net.syrupstudios.syruplibrary.config.diagnostic.ConfigIssueSeverity;
import net.syrupstudios.syruplibrary.config.diagnostic.ConfigLoadResult;
import net.syrupstudios.syruplibrary.libs.kyori.adventure.text.Component;

/** Reloads Syrup Essentials configuration and refreshes command trees. */
public final class ConfigCommands {
    private ConfigCommands() {
    }

    /** Registers {@code /syrupessentials reload}. */
    public static void register(SyrupCommandRegistrar registrar) {
        registrar.command("reload", SyrupCommandRegistrar.Access.GAME_MASTERS,
                command -> command.executes(ConfigCommands::reload));
    }

    private static int reload(CommandContext<SyrupCommandSource> context) {
        ConfigLoadResult result = SyrupEssentialsConfig.reload();
        if (!result.successful()) {
            String error = result.cause() == null || result.cause().getMessage() == null
                    ? "see the server log"
                    : result.cause().getMessage();
            context.getSource().sendFailure(Component.text(
                    "Unable to reload Syrup Essentials config: " + error
            ));
            return 0;
        }

        for (ConfigIssue issue : result.issues()) {
            if (issue.severity() == ConfigIssueSeverity.WARNING) {
                context.getSource().sendSuccess(Component.text(
                        "Config warning at " + issue.path() + ": " + issue.message()
                ), false);
            }
        }

        context.getSource().server().resendCommands();

        String message = "Reloaded Syrup Essentials config from " + SyrupEssentialsConfig.getPath()
                + ". Command namespace settings take effect after a restart";
        long warningCount = result.issues().stream()
                .filter(issue -> issue.severity() == ConfigIssueSeverity.WARNING)
                .count();
        if (warningCount > 0) {
            message += " with " + warningCount + " warning(s)";
        }
        context.getSource().sendSuccess(Component.text(message), true);
        return 1;
    }
}
