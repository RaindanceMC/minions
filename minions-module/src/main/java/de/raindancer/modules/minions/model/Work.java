package de.raindancer.modules.minions.model;

import de.raindancer.core.world.safety.Spot;
import org.bukkit.Material;

import java.util.List;
import java.util.UUID;

/** One piece of work a rule picked; the service does it. */
public sealed interface Work {

    /** Where the minion turns to while it works. */
    Spot target();

    /** A grown crop: take what it drops, plant it again. */
    record Harvest(Spot target) implements Work {
    }

    /** Blocks to take away top down: a melon, or a column of cane above its bottom piece. */
    record Cut(Spot target, List<Spot> pieces) implements Work {
    }

    /** A tree's logs, and the ground spots a sapling goes back on. */
    record Fell(Spot target, List<Spot> logs, List<Spot> plantAt, Material sapling) implements Work {
    }

    record Shear(Spot target, UUID animal) implements Work {
    }

    record Breed(Spot target, UUID first, UUID second, Material food) implements Work {
    }

    record PickUp(Spot target, UUID item) implements Work {
    }
}
