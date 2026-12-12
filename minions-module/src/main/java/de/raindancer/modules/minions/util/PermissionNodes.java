package de.raindancer.modules.minions.util;

import org.bukkit.Server;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;

import java.util.List;

/**
 * What this module asks about somebody, registered in code because a hosted module has no descriptor. An
 * unregistered node would mean "operators only" and refuse {@code /minions} to every player.
 */
public final class PermissionNodes {

    /** {@code /minions}, placing and tending your own. */
    public static final String USE = "rainsminions.use";

    /** Opening, emptying and picking up anybody's minion. */
    public static final String ADMIN = "rainsminions.admin";

    private PermissionNodes() {
    }

    public static List<Permission> declared() {
        return List.of(
                new Permission(USE, "Place, tend and buy minions", PermissionDefault.TRUE),
                new Permission(ADMIN, "Manage anybody's minions", PermissionDefault.OP));
    }

    /** @return how many were added */
    public static int register(Server server) {
        if (server == null) {
            return 0;
        }
        int added = 0;
        for (Permission permission : declared()) {
            if (server.getPluginManager().getPermission(permission.getName()) != null) {
                continue;
            }
            try {
                server.getPluginManager().addPermission(permission);
                added++;
            } catch (IllegalArgumentException alreadyThere) {
                // Registered by another copy between the check and the add.
            }
        }
        return added;
    }
}
