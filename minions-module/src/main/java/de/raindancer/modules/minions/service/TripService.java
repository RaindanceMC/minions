package de.raindancer.modules.minions.service;

import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.MinionBody;
import de.raindancer.modules.minions.model.Work;
import de.raindancer.modules.minions.rules.TripRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Lidded;
import org.bukkit.block.data.BlockData;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A minion going about one piece of work where one can see it: out to the block, its strokes with the block's own
 * particles and sounds, the work done on the last one, and back to its chest carrying what it got.
 *
 * <p>What it gets is already in the chest or its storage when the work is done; the carrying is only shown. So a
 * chunk unloading or the server stopping halfway home loses nothing and doubles nothing. Every step runs on the
 * region thread of the minion's spot and does nothing once its body is gone.
 */
public final class TripService implements IMinionsService {

    private final Plugin plugin;
    private final BodyService bodies;
    private final TripRule rule = new TripRule();
    private final Set<UUID> busy = ConcurrentHashMap.newKeySet();
    /** What each minion last brought home and from where, so a full one knows where to sulk and with what. */
    private final Map<UUID, Work> lastWork = new ConcurrentHashMap<>();
    private final Map<UUID, Material> lastHeld = new ConcurrentHashMap<>();
    /** Sulking minions, with the way back home from where they stand. */
    private final Map<UUID, Sulk> sulking = new ConcurrentHashMap<>();

    private record Sulk(double x, double z, List<TripRule.Leg> home, Material holding) {
    }

    public TripService(Plugin plugin, BodyService bodies) {
        this.plugin = plugin;
        this.bodies = bodies;
    }

    @Override
    public void settings(MinionsSettings settings) {
        // A trip goes the same whatever the settings say.
    }

    /** Whether it is out on a trip; safe from any thread. */
    public boolean busy(UUID minion) {
        return busy.contains(minion);
    }

    public void forget(UUID minion) {
        busy.remove(minion);
        lastWork.remove(minion);
        lastHeld.remove(minion);
        sulking.remove(minion);
    }

    /** Whether it stands sulking out by its crops; a body put back at its spot (its chunk reloaded) is not. */
    public boolean sulking(UUID minion) {
        Sulk sulk = sulking.get(minion);
        if (sulk == null) {
            return false;
        }
        boolean there = bodies.where(minion)
                .map(at -> Math.hypot(at.getX() - sulk.x(), at.getZ() - sulk.z()) < 0.3).orElse(false);
        if (!there) {
            sulking.remove(minion);
        }
        return there;
    }

    /**
     * Full, so it takes what it last brought home back out to where it got it and sulks there with it in its arms:
     * anyone passing sees at a glance that its chest wants emptying. With nothing brought home yet it sulks at its
     * spot with {@code fallback}.
     */
    public void sulk(Minion minion, World world, Material fallback) {
        UUID id = minion.id();
        if (sulking(id) || !busy.add(id)) {
            return;
        }
        Material holding = lastHeld.getOrDefault(id, fallback);
        Location home = BodyService.location(world, minion.spot(), minion.yaw());
        Work work = lastWork.get(id);
        TripRule.Trip trip = work == null ? null : rule.plan(minion.spot(), work, open(world));
        List<TripRule.Leg> out = trip == null ? List.of() : trip.out();
        List<TripRule.Leg> back = trip == null ? List.of() : trip.back();
        double x = out.isEmpty() ? minion.spot().centreX() : out.getLast().x();
        double z = out.isEmpty() ? minion.spot().centreZ() : out.getLast().z();
        later(home, 0, id, () -> bodies.hold(id, holding));
        int t = 0;
        for (TripRule.Leg leg : out) {
            int at = t;
            later(home, at, id, () -> bodies.walk(id, leg.x(), leg.z(), leg.yaw(), leg.ticks(), holding != null));
            t += leg.ticks();
        }
        Scheduling.regionLater(plugin, home, Math.max(1, t), () -> {
            busy.remove(id);
            if (bodies.shown(id)) {
                sulking.put(id, new Sulk(x, z, back, holding));
                bodies.play(id, MinionBody.SULK);
            }
        });
    }

    /**
     * A second of sulking: it keeps its pose and its harvest (a body shown afresh lost both), a little rain cloud
     * hangs over its head, and now and then it stamps its foot.
     */
    public void sulkTick(UUID minion, World world, boolean stomp) {
        Sulk sulk = sulking.get(minion);
        if (sulk == null) {
            return;
        }
        bodies.hold(minion, sulk.holding());
        bodies.play(minion, MinionBody.SULK);
        if (stomp) {
            bodies.act(minion, MinionBody.STOMP);
        }
        bodies.where(minion).ifPresent(at -> {
            Location cloud = at.clone().add(0, MinionBody.HEIGHT + 0.35, 0);
            world.spawnParticle(Particle.DUST, cloud, 4, 0.12, 0.03, 0.12, 0,
                    new Particle.DustOptions(org.bukkit.Color.fromRGB(0x8A8F98), 1.1f));
            world.spawnParticle(Particle.FALLING_WATER, cloud.clone().add(0, -0.08, 0), 2, 0.1, 0, 0.1, 0);
        });
    }

    /** Emptied again: it walks home with what it carried, puts it away and goes back to work. */
    public void unsulk(Minion minion, World world, Optional<BlockFace> chest) {
        UUID id = minion.id();
        Sulk sulk = sulking.remove(id);
        if (sulk == null || !busy.add(id)) {
            return;
        }
        Location home = BodyService.location(world, minion.spot(), minion.yaw());
        int t = 0;
        for (TripRule.Leg leg : sulk.home()) {
            int at = t;
            later(home, at, id, () -> bodies.walk(id, leg.x(), leg.z(), leg.yaw(), leg.ticks(), sulk.holding() != null));
            t += leg.ticks();
        }
        int total = putAway(minion, world, chest, id, home, t, () -> sulk.holding() != null);
        Scheduling.regionLater(plugin, home, Math.max(1, total), () -> {
            busy.remove(id);
            settle(minion, world, chest, id);
        });
    }

    private static Predicate<Spot> open(World world) {
        return spot -> {
            Block feet = world.getBlockAt(spot.x(), spot.y(), spot.z());
            return feet.isPassable() && !feet.isLiquid();
        };
    }


    /**
     * Starts the trip; on its own region thread.
     *
     * @param chest  the side of its spot its chest is on, if it has one
     * @param doWork does the work to the world and keeps what it got; returns what to carry home, or empty when the
     *               block was no longer there to work (someone was quicker)
     */
    public void start(Minion minion, World world, Work work, Optional<BlockFace> chest, Supplier<Optional<Material>> doWork) {
        UUID id = minion.id();
        if (!busy.add(id)) {
            return;
        }
        Location home = BodyService.location(world, minion.spot(), minion.yaw());
        TripRule.Trip trip = rule.plan(minion.spot(), work, open(world));
        Spot target = work.target();
        float towards = TripRule.yaw(target.centreX() - minion.spot().centreX(), target.centreZ() - minion.spot().centreZ());

        int t = 0;
        if (trip.out().isEmpty()) {
            later(home, 0, id, () -> bodies.face(id, towards, TripRule.TURN_TICKS));
        }
        for (TripRule.Leg leg : trip.out()) {
            int at = t;
            later(home, at, id, () -> bodies.walk(id, leg.x(), leg.z(), leg.yaw(), leg.ticks(), false));
            t += leg.ticks();
        }
        later(home, trip.arrive(), id, () -> bodies.stand(id, false));
        boolean bends = work instanceof Work.Breed || work instanceof Work.PickUp;
        for (int stroke = 0; stroke < trip.strokes(); stroke++) {
            int begin = trip.arrive() + stroke * TripRule.STROKE_TICKS;
            later(home, begin, id, () -> bodies.act(id, bends ? MinionBody.BEND : MinionBody.STROKE));
            boolean last = stroke == trip.strokes() - 1;
            if (!last) {
                later(home, begin + TripRule.HIT_AT, id, () -> hit(world, work, false));
            }
        }
        Material[] carried = new Material[1];
        later(home, trip.impact(), id, () -> {
            hit(world, work, true);
            carried[0] = doWork.get().orElse(null);
            bodies.hold(id, carried[0]);
            if (carried[0] != null) {
                lastWork.put(id, work);
                lastHeld.put(id, carried[0]);
            }
        });

        t = trip.leave();
        for (TripRule.Leg leg : trip.back()) {
            int at = t;
            later(home, at, id, () -> bodies.walk(id, leg.x(), leg.z(), leg.yaw(), leg.ticks(), carried[0] != null));
            t += leg.ticks();
        }
        int done = putAway(minion, world, chest, id, home, t, () -> carried[0] != null);
        Scheduling.regionLater(plugin, home, Math.max(1, Math.max(done, trip.total())), () -> {
            busy.remove(id);
            settle(minion, world, chest, id);
        });
    }

    /** Turns to its chest at {@code from} and, if it carries anything then, puts it in with the lid up; returns when it is done. */
    private int putAway(Minion minion, World world, Optional<BlockFace> chest, UUID id, Location home, int from,
                        BooleanSupplier carrying) {
        float atChest = chest.filter(side -> side != BlockFace.DOWN).map(TripService::yawOf).orElse(minion.yaw());
        later(home, from, id, () -> {
            bodies.stand(id, carrying.getAsBoolean());
            bodies.face(id, atChest, TripRule.TURN_TICKS);
        });
        later(home, from + TripRule.TURN_TICKS, id, () -> {
            if (carrying.getAsBoolean()) {
                bodies.act(id, MinionBody.PUT);
                chest.ifPresent(side -> lid(world, minion.spot(), side, true));
            }
        });
        later(home, from + TripRule.TURN_TICKS + TripRule.PUT_TICKS / 2, id, () -> bodies.hold(id, null));
        return from + TripRule.TURN_TICKS + TripRule.PUT_TICKS;
    }

    /** Home again: lid shut, facing the way it was put down, hands empty. */
    private void settle(Minion minion, World world, Optional<BlockFace> chest, UUID id) {
        chest.ifPresent(side -> lid(world, minion.spot(), side, false));
        bodies.stand(id, false);
        bodies.face(id, minion.yaw(), TripRule.TURN_TICKS);
        bodies.hold(id, null);
    }

    /** A step of the trip, skipped once the body is gone (its chunk unloaded, it was picked up). */
    private void later(Location home, int ticks, UUID id, Runnable step) {
        Runnable guarded = () -> {
            if (bodies.shown(id)) {
                step.run();
            }
        };
        if (ticks <= 0) {
            Scheduling.region(plugin, home, guarded);
        } else {
            Scheduling.regionLater(plugin, home, ticks, guarded);
        }
    }

    /**
     * The tool coming down: the block's own crumbs and its hit sound, its break sound on the last stroke. Animals and
     * items have no block to crumble; the shears snip, an item is picked up, breeding shows the animals' own hearts.
     */
    private static void hit(World world, Work work, boolean last) {
        Spot target = work.target();
        Block block = world.getBlockAt(target.x(), target.y(), target.z());
        Location centre = block.getLocation().add(0.5, 0.5, 0.5);
        switch (work) {
            case Work.Shear ignored -> {
                world.playSound(centre, last ? Sound.ENTITY_SHEEP_SHEAR : Sound.ITEM_ARMOR_EQUIP_LEATHER, 0.5f, 1.2f);
                return;
            }
            case Work.PickUp ignored -> {
                world.playSound(centre, Sound.ENTITY_ITEM_PICKUP, 0.4f, 1.4f);
                return;
            }
            case Work.Breed ignored -> {
                return;
            }
            default -> {
            }
        }
        if (block.getType().isAir()) {
            return;
        }
        BlockData data = block.getBlockData();
        world.spawnParticle(Particle.BLOCK, centre, last ? 14 : 6, 0.25, 0.25, 0.25, 0, data);
        var sounds = data.getSoundGroup();
        world.playSound(centre, last ? sounds.getBreakSound() : sounds.getHitSound(), last ? 0.7f : 0.45f,
                sounds.getPitch() * (last ? 1f : 0.8f));
    }

    private static void lid(World world, Spot spot, BlockFace side, boolean open) {
        Block chest = world.getBlockAt(spot.x(), spot.y(), spot.z()).getRelative(side);
        if (chest.getState(false) instanceof Lidded lidded) {
            if (open) {
                lidded.open();
            } else {
                lidded.close();
            }
        }
    }

    private static float yawOf(BlockFace side) {
        return TripRule.yaw(side.getModX(), side.getModZ());
    }
}
