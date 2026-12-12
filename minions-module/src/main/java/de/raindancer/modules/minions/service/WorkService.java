package de.raindancer.modules.minions.service;

import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.world.protection.Land;
import de.raindancer.core.world.protection.LandAction;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Creature;
import de.raindancer.modules.minions.model.Field;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Loose;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.Work;
import de.raindancer.modules.minions.rules.CatchUpRule;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.rules.ShepherdRule;
import de.raindancer.modules.minions.rules.StorageRule;
import de.raindancer.modules.minions.rules.WorkRule;
import de.raindancer.modules.minions.util.WorldField;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Sheep;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Minions at work: once per interval each minion that can be seen does one piece of work on its region's thread,
 * and one that was asleep first makes up for the time. What it gathers goes into the chest or barrel beside it
 * first, then into its own storage.
 *
 * <p>Blocks are changed directly, never broken by a fake player: no break events fire, so no job pays and no skill
 * levels for what a minion does.
 */
public final class WorkService implements IMinionsService {

    private static final Map<Material, Material> REPLANT = Map.of(Material.WHEAT, Material.WHEAT_SEEDS,
            Material.CARROTS, Material.CARROT, Material.POTATOES, Material.POTATO,
            Material.BEETROOTS, Material.BEETROOT_SEEDS, Material.NETHER_WART, Material.NETHER_WART);
    /** One in this many idle seconds it scratches its head, leans on its tool or looks about. */
    private static final int GESTURE_ODDS = 14;
    private static final List<BlockFace> BESIDE = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH,
            BlockFace.WEST, BlockFace.DOWN);

    private final Plugin plugin;
    private final MinionService minions;
    private final BodyService bodies;
    private final TripService trips;
    private final Land land;
    private final WorkRule work = new WorkRule();
    private final ShepherdRule shepherd = new ShepherdRule();
    private final StorageRule storage = new StorageRule();
    private final CatchUpRule catchUp = new CatchUpRule();
    private final PlacementRule placement;
    private final Map<UUID, Long> due = new ConcurrentHashMap<>();
    private volatile MinionsSettings settings;
    private volatile boolean paused;

    public WorkService(Plugin plugin, MinionService minions, BodyService bodies, TripService trips, Land land,
                       PlacementRule placement, MinionsSettings settings) {
        this.plugin = plugin;
        this.minions = minions;
        this.bodies = bodies;
        this.trips = trips;
        this.land = land;
        this.placement = placement;
        this.settings = settings;
    }

    @Override
    public void settings(MinionsSettings settings) {
        this.settings = settings;
    }

    /** Every second, on the global thread: hands each minion that is due to its own region. */
    public void tick(long now) {
        if (!settings.working()) {
            paused = true;
            return;
        }
        if (paused) {
            // Time spent switched off is not made up for afterwards.
            paused = false;
            minions.all().forEach(minion -> minions.change(minion.id(), m -> m.withLastWorked(now)));
        }
        for (Minion minion : minions.all()) {
            if (!bodies.standing(minion.id()) || trips.busy(minion.id())) {
                continue;
            }
            World world = plugin.getServer().getWorld(minion.spot().world());
            if (world == null) {
                continue;
            }
            Location home = BodyService.location(world, minion.spot(), 0);
            if (now < due.getOrDefault(minion.id(), 0L)) {
                boolean gesture = ThreadLocalRandom.current().nextInt(GESTURE_ODDS) == 0;
                Scheduling.region(plugin, home, () -> {
                    if (trips.sulking(minion.id())) {
                        trips.sulkTick(minion.id(), world, gesture);
                    } else {
                        bodies.idle(minion.id(), gesture);
                    }
                });
                continue;
            }
            due.put(minion.id(), now + minion.stats().intervalSeconds() * 1000L);
            Scheduling.region(plugin, home, () -> work(minion.id(), now));
        }
    }

    public void forget(UUID minion) {
        due.remove(minion);
        trips.forget(minion);
    }

    private void work(UUID id, long now) {
        Minion minion = minions.get(id).orElse(null);
        World world = minion == null ? null : plugin.getServer().getWorld(minion.spot().world());
        if (world == null || !bodies.shown(id)) {
            return;
        }
        long away = now - minion.lastWorked();
        if (minion.lastWorked() > 0 && away > 2_000L * minion.stats().intervalSeconds()) {
            Map<Material, Integer> made = catchUp.gathered(survey(minion, world), away, minion.stats());
            keep(minion, world, made, now);
            minion = minions.get(id).orElse(minion);
        }
        if (minion.full()) {
            bodies.star(id, BodyService.FULL);
            minions.change(id, m -> m.withLastWorked(now));
            trips.sulk(minion, world, minion.stored().keySet().stream().filter(kind -> !isSeed(kind)).findFirst()
                    .orElse(null));
            return;
        }
        if (trips.sulking(id)) {
            // Emptied while it sulked: home first, back to work on its next turn.
            bodies.star(id, BodyService.IDLE);
            trips.unsulk(minion, world, chestSide(minion, world));
            return;
        }
        Optional<Work> next = minion.job() == Job.SHEPHERD ? shepherdWork(minion, world)
                : work.next(minion.job(), minion.spot(), minion.stats().radius(), field(minion, world));
        if (next.isEmpty()) {
            bodies.star(id, BodyService.IDLE);
            minions.change(id, m -> m.withLastWorked(now));
            return;
        }
        Work job = next.get();
        bodies.star(id, BodyService.WORKING);
        trips.start(minion, world, job, chestSide(minion, world), () -> {
            Minion now2 = minions.get(id).orElse(null);
            if (now2 == null) {
                return Optional.empty();
            }
            Map<Material, Integer> got = perform(job, world, now2);
            Minion after = keep(now2, world, got, System.currentTimeMillis());
            bodies.star(id, after != null && after.full() ? BodyService.FULL : BodyService.WORKING);
            return got.keySet().stream().filter(kind -> !isSeed(kind)).findFirst()
                    .or(() -> got.keySet().stream().findFirst());
        });
    }

    /** What it shows in its hands: the crop, not the seeds that came with it. */
    private static boolean isSeed(Material kind) {
        return REPLANT.containsValue(kind) && kind != Material.CARROT && kind != Material.POTATO
                && kind != Material.NETHER_WART;
    }

    /** Puts what it got into the chest beside it, then into its storage; anything that fits neither drops. */
    private Minion keep(Minion minion, World world, Map<Material, Integer> got, long now) {
        Map<Material, Integer> rest = new EnumMap<>(Material.class);
        rest.putAll(got);
        chest(minion, world).ifPresent(inventory -> {
            Map<Material, Integer> left = new EnumMap<>(Material.class);
            for (ItemStack stack : stacks(rest)) {
                inventory.addItem(stack).values().forEach(over -> left.merge(over.getType(), over.getAmount(),
                        Integer::sum));
            }
            rest.clear();
            rest.putAll(left);
        });
        List<Map<Material, Integer>> spilled = new ArrayList<>();
        Minion after = minions.change(minion.id(), m -> {
            StorageRule.Stored stored = storage.add(m.stored(), rest, m.stats().capacity());
            spilled.clear();
            spilled.add(stored.left());
            return m.withStored(stored.stored()).withLastWorked(now);
        }).orElse(null);
        if (!spilled.isEmpty()) {
            Location at = BodyService.location(world, minion.spot(), 0);
            stacks(spilled.getFirst()).forEach(stack -> world.dropItemNaturally(at, stack));
        }
        return after;
    }

    public static List<ItemStack> stacks(Map<Material, Integer> items) {
        List<ItemStack> stacks = new ArrayList<>();
        items.forEach((material, amount) -> {
            int left = amount;
            while (left > 0) {
                int size = Math.min(left, material.getMaxStackSize());
                stacks.add(new ItemStack(material, size));
                left -= size;
            }
        });
        return stacks;
    }

    private Optional<Inventory> chest(Minion minion, World world) {
        Block at = world.getBlockAt(minion.spot().x(), minion.spot().y(), minion.spot().z());
        return chestSide(minion, world).map(face -> ((Container) at.getRelative(face).getState(false)).getInventory());
    }

    /** Which side of its spot its chest or barrel is on: beside it first, then under it. */
    private Optional<BlockFace> chestSide(Minion minion, World world) {
        Block at = world.getBlockAt(minion.spot().x(), minion.spot().y(), minion.spot().z());
        for (BlockFace face : BESIDE) {
            if (at.getRelative(face).getState(false) instanceof Container) {
                return Optional.of(face);
            }
        }
        return Optional.empty();
    }

    private Field field(Minion minion, World world) {
        Spot spot = minion.spot();
        boolean wild = land.areaAt(BodyService.location(world, spot, 0)).isEmpty();
        return new WorldField(world, (x, z) -> placement.mayTouch(wild,
                land.areaAt(new Location(world, x, spot.y(), z))
                        .map(area -> area.may(minion.owner(), LandAction.BREAK))));
    }

    private Map<Material, Integer> perform(Work job, World world, Minion minion) {
        Map<Material, Integer> got = new EnumMap<>(Material.class);
        switch (job) {
            case Work.Harvest harvest -> {
                Block block = block(world, harvest.target());
                if (!(block.getBlockData() instanceof Ageable ripe) || ripe.getAge() < ripe.getMaximumAge()) {
                    // Someone harvested it while the minion walked over.
                    return got;
                }
                Material crop = block.getType();
                block.getDrops(new ItemStack(Material.IRON_HOE)).forEach(drop -> add(got, drop));
                Material seed = REPLANT.get(crop);
                if (seed != null) {
                    got.computeIfPresent(seed, (kind, amount) -> amount > 1 ? amount - 1 : null);
                }
                if (block.getBlockData() instanceof Ageable young) {
                    young.setAge(0);
                    block.setBlockData(young, false);
                }
            }
            case Work.Cut cut -> {
                for (Spot piece : cut.pieces()) {
                    Block block = block(world, piece);
                    if (block.getType().isAir() || block.isLiquid()) {
                        continue;
                    }
                    block.getDrops().forEach(drop -> add(got, drop));
                    block.setType(Material.AIR);
                }
            }
            case Work.Fell fell -> {
                for (Spot log : fell.logs()) {
                    Block block = block(world, log);
                    if (!WorkRule.isLog(block.getType())) {
                        continue;
                    }
                    block.getDrops().forEach(drop -> add(got, drop));
                    block.setType(Material.AIR);
                }
                for (Spot spot : fell.plantAt()) {
                    Block ground = block(world, spot);
                    if (ground.getType().isAir()) {
                        ground.setType(fell.sapling());
                    }
                }
            }
            case Work.Shear shear -> {
                if (world.getEntity(shear.animal()) instanceof Sheep sheep && sheep.readyToBeSheared()) {
                    sheep.setSheared(true);
                    Material wool = Material.matchMaterial(sheep.getColor().name() + "_WOOL");
                    got.put(wool == null ? Material.WHITE_WOOL : wool, 1 + ThreadLocalRandom.current().nextInt(3));
                }
            }
            case Work.Breed breed -> {
                if (world.getEntity(breed.first()) instanceof Animals first
                        && world.getEntity(breed.second()) instanceof Animals second
                        && chest(minion, world).map(inventory -> take(inventory, breed.food(), 2)).orElse(false)) {
                    first.setLoveModeTicks(600);
                    second.setLoveModeTicks(600);
                }
            }
            case Work.PickUp pickUp -> {
                if (world.getEntity(pickUp.item()) instanceof Item item && item.isValid()
                        && !item.getItemStack().hasItemMeta()) {
                    add(got, item.getItemStack());
                    item.remove();
                }
            }
        }
        return got;
    }

    private static boolean take(Inventory inventory, Material food, int amount) {
        if (!inventory.containsAtLeast(new ItemStack(food), amount)) {
            return false;
        }
        inventory.removeItem(new ItemStack(food, amount));
        return true;
    }

    private static Block block(World world, Spot spot) {
        return world.getBlockAt(spot.x(), spot.y(), spot.z());
    }

    private static void add(Map<Material, Integer> got, ItemStack drop) {
        if (drop != null && !drop.getType().isAir() && drop.getAmount() > 0) {
            got.merge(drop.getType(), drop.getAmount(), Integer::sum);
        }
    }

    private Optional<Work> shepherdWork(Minion minion, World world) {
        int radius = minion.stats().radius();
        List<Creature> animals = new ArrayList<>();
        List<Loose> items = new ArrayList<>();
        for (Entity entity : nearby(minion, world)) {
            Spot at = new Spot(world.getName(), entity.getLocation().getBlockX(), entity.getLocation().getBlockY(),
                    entity.getLocation().getBlockZ());
            if (entity instanceof Item item) {
                items.add(new Loose(item.getUniqueId(), at, item.getItemStack().getType()));
            } else if (entity instanceof Animals animal && ShepherdRule.FOOD.containsKey(animal.getType())) {
                animals.add(new Creature(animal.getUniqueId(), at, animal.getType(), animal.isAdult(),
                        animal.canBreed() && animal.getLoveModeTicks() <= 0,
                        animal instanceof Sheep sheep && sheep.readyToBeSheared()));
            }
        }
        Set<Material> foods = new HashSet<>();
        chest(minion, world).ifPresent(inventory -> ShepherdRule.FOOD.values().stream()
                .filter(food -> inventory.containsAtLeast(new ItemStack(food), 2)).forEach(foods::add));
        return shepherd.next(minion.spot(), radius, animals, items, foods, settings.animalCap());
    }

    private static java.util.Collection<Entity> nearby(Minion minion, World world) {
        double reach = minion.stats().radius() + 0.5;
        return world.getNearbyEntities(BodyService.location(world, minion.spot(), 0).add(0, 0.5, 0), reach, 2.5,
                reach);
    }

    /** What grows around it, for {@link CatchUpRule}. */
    private Map<String, Integer> survey(Minion minion, World world) {
        Map<String, Integer> found = new HashMap<>();
        if (minion.job() == Job.SHEPHERD) {
            for (Entity entity : nearby(minion, world)) {
                if (entity instanceof Sheep sheep && sheep.isAdult()) {
                    found.merge(sheep.getColor().name() + "_WOOL", 1, Integer::sum);
                } else if (entity instanceof Animals animal && animal.getType().name().equals("CHICKEN")) {
                    found.merge("CHICKEN", 1, Integer::sum);
                }
            }
            return found;
        }
        Field field = field(minion, world);
        Spot home = minion.spot();
        for (int[] offset : WorkRule.around(minion.stats().radius())) {
            for (int dy = -1; dy <= 1; dy++) {
                int x = home.x() + offset[0];
                int y = home.y() + dy;
                int z = home.z() + offset[1];
                Material type = field.type(x, y, z);
                String key = switch (minion.job()) {
                    case FARMER -> WorkRule.CROPS.contains(type) ? type.name() : null;
                    case HARVESTER -> harvesterSource(type, field.type(x, y - 1, z));
                    case LUMBERJACK -> treeSource(type, field.type(x, y - 1, z));
                    case SHEPHERD -> null;
                };
                if (key != null) {
                    found.merge(key, 1, Integer::sum);
                }
            }
        }
        return found;
    }

    private static String harvesterSource(Material type, Material below) {
        if (type == Material.ATTACHED_MELON_STEM || type == Material.MELON_STEM) {
            return "MELON";
        }
        if (type == Material.ATTACHED_PUMPKIN_STEM || type == Material.PUMPKIN_STEM) {
            return "PUMPKIN";
        }
        return WorkRule.COLUMNS.contains(type) && below != type ? type.name() : null;
    }

    private static String treeSource(Material type, Material below) {
        if (!WorkRule.GROUND.contains(below)) {
            return null;
        }
        if (WorkRule.isLog(type)) {
            return type.name();
        }
        if (type == Material.MANGROVE_PROPAGULE) {
            return Material.MANGROVE_LOG.name();
        }
        if (type.name().endsWith("_SAPLING")) {
            Material log = Material.matchMaterial(type.name().replace("_SAPLING", "_LOG"));
            return log == null ? null : log.name();
        }
        return null;
    }
}
