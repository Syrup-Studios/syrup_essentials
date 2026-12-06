package net.syrupstudios.syrupessentials.util;

/** Builds the command text used by clickable chat actions. */
public final class CommandUtil {
    private static String commandPrefix = "/";

    private CommandUtil() {
    }

    /** Selects the namespaced prefix ({@code /syrupessentials}) or the plain prefix ({@code /}). */
    public static void setNamespaced(boolean namespaced) {
        commandPrefix = namespaced ? "/syrupessentials " : "/";
    }

    public static String commandPath(String command) {
        return commandPrefix + command;
    }
}
