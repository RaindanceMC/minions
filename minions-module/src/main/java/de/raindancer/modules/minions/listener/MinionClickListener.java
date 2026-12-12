package de.raindancer.modules.minions.listener;

import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.service.BodyService;
import de.raindancer.modules.minions.service.TendService;
import de.raindancer.modules.minions.util.PermissionNodes;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;

/** Right clicking a minion opens it for its owner; anybody else is told whose it is. */
public final class MinionClickListener implements IMinionsListener {

    private final TendService service;
    private final BodyService bodies;
    private final PlacementRule rule;
    private final Messages messages;
    private final BiConsumer<Player, UUID> open;

    public MinionClickListener(TendService service, BodyService bodies, PlacementRule rule, Messages messages,
                               BiConsumer<Player, UUID> open) {
        this.service = service;
        this.bodies = bodies;
        this.rule = rule;
        this.messages = messages;
        this.open = open;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEntityEvent event) {
        Optional<Minion> minion = bodies.minionOf(event.getRightClicked()).flatMap(id -> service.minions().get(id));
        if (minion.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) {
            // The off hand fires the same click a second time; one menu is enough.
            return;
        }
        Player player = event.getPlayer();
        if (rule.mayManage(minion.get().owner(), player.getUniqueId(), player.hasPermission(PermissionNodes.ADMIN))) {
            open.accept(player, minion.get().id());
            return;
        }
        String owner = player.getServer().getOfflinePlayer(minion.get().owner()).getName();
        messages.send(player, "minions.not-yours-to-open", "owner", owner == null ? "somebody" : owner);
    }
}
