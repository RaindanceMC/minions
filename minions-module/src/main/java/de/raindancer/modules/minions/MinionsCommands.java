package de.raindancer.modules.minions;

import de.raindancer.modules.api.ModuleCommand;
import de.raindancer.modules.minions.command.MinionsCommand;
import de.raindancer.modules.minions.util.PermissionNodes;

import java.util.List;

/**
 * Declared at bootstrap, filled in when the module starts: Paper registers commands before any plugin is
 * enabled, so the command asks for the services when it runs and the host answers for it until then.
 */
public final class MinionsCommands {

    private static volatile MinionsServices services;

    private MinionsCommands() {
    }

    public static List<ModuleCommand> declared() {
        return List.of(ModuleCommand.of("minions", "Your minions, and buying minions and slots",
                        new MinionsCommand(MinionsCommands::require))
                .aliased("minion")
                .taking("opens your minions")
                .needing(PermissionNodes.USE));
    }

    static void ready(MinionsServices live) {
        services = live;
    }

    static void stopped() {
        services = null;
    }

    private static MinionsServices require() {
        MinionsServices live = services;
        if (live == null) {
            throw new IllegalStateException("the minions module is not running");
        }
        return live;
    }
}
