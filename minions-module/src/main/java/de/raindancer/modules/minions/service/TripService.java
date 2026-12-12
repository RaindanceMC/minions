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

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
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
        TripRule.Trip trip = rule.plan(minion.spot(), work, spot -> {
            Block feet = world.getBlockAt(spot.x(), spot.y(), spot.z());
            return feet.isPassable() && !feet.isLiquid();
        });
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
        });

        t = trip.leave();
        for (TripRule.Leg leg : trip.back()) {
            int at = t;
            later(home, at, id, () -> bodies.walk(id, leg.x(), leg.z(), leg.yaw(), leg.ticks(), carried[0] != null));
            t += leg.ticks();
        }
        float atChest = chest.filter(side -> side != BlockFace.DOWN).map(TripService::yawOf).orElse(minion.yaw());
        int home0 = t;
        later(home, home0, id, () -> {
            bodies.stand(id, carried[0] != null);
            bodies.face(id, atChest, TripRule.TURN_TICKS);
        });
        later(home, home0 + TripRule.TURN_TICKS, id, () -> {
            if (carried[0] != null) {
                bodies.act(id, MinionBody.PUT);
                chest.ifPresent(side -> lid(world, minion.spot(), side, true));
            }
        });
        later(home, home0 + TripRule.TURN_TICKS + TripRule.PUT_TICKS / 2, id, () -> bodies.hold(id, null));
        Scheduling.regionLater(plugin, home, Math.max(1, trip.total()), () -> {
            busy.remove(id);
            chest.ifPresent(side -> lid(world, minion.spot(), side, false));
            bodies.stand(id, false);
            bodies.face(id, minion.yaw(), TripRule.TURN_TICKS);
            bodies.hold(id, null);
        });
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
