package de.raindancer.modules.minions.service;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.social.economy.EconomyResult;
import de.raindancer.core.social.economy.Fees;
import de.raindancer.core.social.economy.Money;
import de.raindancer.core.ui.messages.Messages;
import de.raindancer.core.ui.text.Markup;
import de.raindancer.core.world.protection.Land;
import de.raindancer.core.world.protection.LandAction;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.MinionKind;
import de.raindancer.modules.minions.model.TierStats;
import de.raindancer.modules.minions.rules.PlacementRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** What a player does with minions: place, collect, upgrade, pick up, and buy minions and slots. */
public final class TendService implements IMinionsService {

    private static final String SOURCE = "minions.shop";

    private final Plugin plugin;
    private final MinionService minions;
    private final BodyService bodies;
    private final WorkService work;
    private final MinionItems items;
    private final Messages messages;
    private final Land land;
    private final PlacementRule rule;

    public TendService(Plugin plugin, MinionService minions, BodyService bodies, WorkService work, MinionItems items,
                       Messages messages, Land land, PlacementRule rule) {
        this.plugin = plugin;
        this.minions = minions;
        this.bodies = bodies;
        this.work = work;
        this.items = items;
        this.messages = messages;
        this.land = land;
        this.rule = rule;
    }

    @Override
    public void settings(MinionsSettings settings) {
        // Reads the settings through MinionService, which is told itself.
    }

    public MinionService minions() {
        return minions;
    }

    public MinionItems items() {
        return items;
    }

    public PlacementRule rule() {
        return rule;
    }

    public int owned(Player player) {
        return minions.ownedBy(player.getUniqueId()).size();
    }

    public int slots(Player player) {
        return minions.slots(player.getUniqueId());
    }

    public boolean mayBuild(Player player, Location at) {
        return land.can(player, at, LandAction.BUILD);
    }

    public boolean taken(Spot spot) {
        return minions.taken(spot);
    }

    /** Room to stand: air or grass there, not water, and nothing solid above its head. */
    public static boolean room(Block block) {
        return block.isReplaceable() && !block.isLiquid() && block.getRelative(0, 1, 0).isPassable();
    }

    public static Spot spotOf(Block block) {
        return new Spot(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    /** Places it, facing back at whoever placed it, and shows it. Runs on the region of {@code block}. */
    public Minion place(Player player, MinionKind kind, Block block) {
        float yaw = player.getLocation().getYaw() + 180;
        Minion minion = new Minion(UUID.randomUUID(), player.getUniqueId(), kind.job(), kind.tier(), spotOf(block),
                yaw, Map.of(), System.currentTimeMillis());
        minions.add(minion);
        bodies.show(minion, block.getWorld());
        messages.send(player, "minions.placed", "minion", Markup.of(title(kind)), "used", owned(player),
                "slots", slots(player));
        return minion;
    }

    public boolean mayManage(Player player, Minion minion) {
        return rule.mayManage(minion.owner(), player.getUniqueId(), player.hasPermission(
                de.raindancer.modules.minions.util.PermissionNodes.ADMIN));
    }

    public boolean near(Player player, Minion minion) {
        if (!player.getWorld().getName().equals(minion.spot().world())) {
            return false;
        }
        Location at = player.getLocation();
        double dx = at.getX() - minion.spot().centreX();
        double dy = at.getY() - minion.spot().y();
        double dz = at.getZ() - minion.spot().centreZ();
        return rule.nearEnough(dx * dx + dy * dy + dz * dz);
    }

    /** Moves what it holds into the player's inventory; what does not fit stays in the minion. */
    public void collect(Player player, UUID id) {
        Optional<Minion> found = minions.get(id);
        if (found.isEmpty() || !mayManage(player, found.get()) || !near(player, found.get())) {
            return;
        }
        int[] moved = {0};
        minions.change(id, minion -> {
            Map<Material, Integer> left = new EnumMap<>(Material.class);
            for (ItemStack stack : WorkService.stacks(minion.stored())) {
                int before = stack.getAmount();
                Map<Integer, ItemStack> over = player.getInventory().addItem(stack);
                int back = over.values().stream().mapToInt(ItemStack::getAmount).sum();
                moved[0] += before - back;
                if (back > 0) {
                    left.merge(stack.getType(), back, Integer::sum);
                }
            }
            return minion.withStored(left);
        });
        messages.send(player, moved[0] > 0 ? "minions.collected" : "minions.collected-nothing", "count", moved[0]);
    }

    public Optional<Rarity> nextTier(Minion minion) {
        return minion.tier().next();
    }

    public static Money price(long drachma) {
        return Fees.currency().ofMajor(drachma);
    }

    public static String money(long drachma) {
        return Fees.format(price(drachma));
    }

    public void upgrade(Player player, UUID id) {
        Optional<Minion> found = minions.get(id);
        if (found.isEmpty() || !mayManage(player, found.get())) {
            return;
        }
        Optional<Rarity> next = nextTier(found.get());
        if (next.isEmpty()) {
            messages.send(player, "minions.top-tier");
            return;
        }
        long price = TierStats.of(next.get()).price();
        if (!pay(player, price, "Minion upgrade")) {
            return;
        }
        Minion upgraded = minions.change(id, minion -> minion.withTier(next.get())).orElse(null);
        if (upgraded == null) {
            Fees.refund(player.getUniqueId(), price(price), "Minion upgrade", SOURCE);
            return;
        }
        reshow(upgraded);
        messages.send(player, "minions.upgraded", "minion", Markup.of(title(upgraded.kind())));
    }

    /** Takes it back as an item. Only an empty minion, so nothing it holds is ever lost to a full inventory. */
    public void pickUp(Player player, UUID id) {
        Optional<Minion> found = minions.get(id);
        if (found.isEmpty() || !mayManage(player, found.get()) || !near(player, found.get())) {
            return;
        }
        if (found.get().storedCount() > 0) {
            collect(player, id);
            if (minions.get(id).map(Minion::storedCount).orElse(0) > 0) {
                messages.send(player, "minions.pick-up-full");
                return;
            }
        }
        Optional<Minion> gone = minions.remove(id);
        if (gone.isEmpty()) {
            return;
        }
        work.forget(id);
        hide(gone.get());
        give(player, items.item(gone.get().kind()));
        messages.send(player, "minions.picked-up", "minion", Markup.of(title(gone.get().kind())));
    }

    public void buy(Player player, Job job) {
        MinionKind kind = new MinionKind(job, Rarity.COMMON);
        if (pay(player, TierStats.of(Rarity.COMMON).price(), "Minion")) {
            give(player, items.item(kind));
            messages.send(player, "minions.bought", "minion", Markup.of(title(kind)));
        }
    }

    public long slotPrice(Player player) {
        return rule.slotPrice(minions.settings().slotPrice(), minions.bought(player.getUniqueId()));
    }

    public boolean mayBuySlot(Player player) {
        return rule.mayBuySlot(minions.settings().slots(), minions.bought(player.getUniqueId()),
                minions.settings().mostSlots());
    }

    public void buySlot(Player player) {
        if (!mayBuySlot(player)) {
            messages.send(player, "minions.slots-maxed", "slots", slots(player));
            return;
        }
        if (pay(player, slotPrice(player), "Minion slot")) {
            minions.addSlot(player.getUniqueId());
            messages.send(player, "minions.slot-bought", "slots", slots(player));
        }
    }

    private boolean pay(Player player, long drachma, String reason) {
        EconomyResult paid = Fees.charge(player.getUniqueId(), price(drachma), reason, SOURCE);
        if (paid.succeeded()) {
            return true;
        }
        messages.send(player, paid.outcome() == EconomyResult.Outcome.NOT_ENOUGH ? "minions.too-poor"
                : "minions.payment-failed", "price", money(drachma));
        return false;
    }

    private static void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values()
                .forEach(over -> player.getWorld().dropItemNaturally(player.getLocation(), over));
    }

    private void reshow(Minion minion) {
        World world = plugin.getServer().getWorld(minion.spot().world());
        if (world != null) {
            Scheduling.region(plugin, BodyService.location(world, minion.spot(), 0), () -> {
                if (bodies.shown(minion.id())) {
                    bodies.show(minion, world);
                }
            });
        }
    }

    private void hide(Minion minion) {
        World world = plugin.getServer().getWorld(minion.spot().world());
        if (world != null) {
            Scheduling.region(plugin, BodyService.location(world, minion.spot(), 0), () -> bodies.hide(minion.id()));
        }
    }

    public static String title(MinionKind kind) {
        return kind.tier().tag() + kind.tier().title() + " " + kind.job().title() + " Minion";
    }

    public List<Minion> of(Player player) {
        return minions.ownedBy(player.getUniqueId());
    }
}
