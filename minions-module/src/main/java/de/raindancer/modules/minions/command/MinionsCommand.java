package de.raindancer.modules.minions.command;

import de.raindancer.modules.minions.MinionsServices;
import de.raindancer.modules.minions.screen.MinionsMenu;
import de.raindancer.modules.minions.util.PermissionNodes;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/** {@code /minions}: your minions, buying more of them and more slots. */
public final class MinionsCommand implements IMinionsCommand {

    private final Supplier<MinionsServices> services;

    public MinionsCommand(Supplier<MinionsServices> services) {
        this.services = services;
    }

    @Override
    public void execute(@NotNull CommandSourceStack source, String @NotNull [] args) {
        MinionsServices live = services.get();
        CommandSender sender = source.getSender();
        if (!(sender instanceof Player player)) {
            live.messages().send(sender, "minions.players-only");
            return;
        }
        if (!player.hasPermission(PermissionNodes.USE)) {
            live.messages().send(player, "minions.no-permission");
            return;
        }
        new MinionsMenu(live, player).open();
    }

    @Override
    public @NotNull Collection<String> suggest(@NotNull CommandSourceStack source, String @NotNull [] args) {
        return List.of();
    }
}
