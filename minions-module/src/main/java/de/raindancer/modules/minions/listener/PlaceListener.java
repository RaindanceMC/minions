package de.raindancer.modules.minions.listener;

import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.minions.model.MinionKind;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.service.TendService;
import de.raindancer.modules.minions.util.PermissionNodes;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** Right clicking a block with a minion puts it on the block clicked. */
public final class PlaceListener implements IMinionsListener {

    private final TendService service;
    private final PlacementRule rule;
    private final Messages messages;

    public PlaceListener(TendService service, PlacementRule rule, Messages messages) {
        this.service = service;
        this.rule = rule;
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(PlayerInteractEvent event) {
        ItemStack held = event.getItem();
        Block clicked = event.getClickedBlock();
        // Only the main hand: the off hand fires the same click a second time.
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND || clicked == null
                || held == null) {
            return;
        }
        Optional<MinionKind> kind = service.items().kindOf(held);
        if (kind.isEmpty()) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (!player.hasPermission(PermissionNodes.USE)) {
            messages.send(player, "minions.no-permission");
            return;
        }
        Block target = clicked.isReplaceable() ? clicked : clicked.getRelative(event.getBlockFace());
        Optional<String> refusal = rule.refusal(service.owned(player), service.slots(player),
                service.mayBuild(player, target.getLocation()), service.taken(TendService.spotOf(target)),
                TendService.room(target));
        if (refusal.isPresent()) {
            messages.send(player, "minions." + refusal.get(), "slots", service.slots(player));
            return;
        }
        service.place(player, kind.get(), target);
        held.setAmount(held.getAmount() - 1);
    }
}
