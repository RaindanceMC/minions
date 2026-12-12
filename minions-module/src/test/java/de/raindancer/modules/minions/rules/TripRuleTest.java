package de.raindancer.modules.minions.rules;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.TierStats;
import de.raindancer.modules.minions.model.Work;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class TripRuleTest {

    private final TripRule rule = new TripRule();
    private static final Spot HOME = new Spot("world", 0, 64, 0);

    private static Spot at(int x, int z) {
        return new Spot("world", x, 64, z);
    }

    @Test
    @DisplayName("it stops short of the crop, facing it, and walks back to its own spot")
    void stopsShort() {
        TripRule.Trip trip = rule.plan(HOME, new Work.Harvest(at(3, 0)));
        TripRule.Leg there = trip.out().getLast();
        assertThat(there.x()).isCloseTo(3.5 - TripRule.REACH, within(1e-6));
        assertThat(there.z()).isCloseTo(0.5, within(1e-6));
        assertThat(there.yaw()).as("facing +x is yaw -90").isCloseTo(-90f, within(1e-3f));
        TripRule.Leg home = trip.back().getLast();
        assertThat(home.x()).isCloseTo(0.5, within(1e-6));
        assertThat(home.z()).isCloseTo(0.5, within(1e-6));
    }

    @Test
    @DisplayName("a fence on the way stops it in front of the fence, and it works from there")
    void stopsAtAFence() {
        Spot fence = at(2, 0);
        TripRule.Trip trip = rule.plan(HOME, new Work.Shear(at(4, 0), UUID.randomUUID()), spot -> !spot.equals(fence));
        TripRule.Leg there = trip.out().getLast();
        assertThat(there.x()).isLessThan(2 - 0.3).isGreaterThan(1.0);
        assertThat(trip.back().getLast().x()).isCloseTo(0.5, within(1e-6));
        assertThat(trip.strokes()).isEqualTo(TripRule.strokes(new Work.Shear(at(4, 0), UUID.randomUUID())));
    }

    @Test
    @DisplayName("blocked right in front of it, it does not step at all")
    void blockedAtOnce() {
        TripRule.Trip trip = rule.plan(HOME, new Work.Shear(at(4, 0), UUID.randomUUID()), spot -> !spot.equals(at(1, 0)));
        assertThat(trip.out()).isEmpty();
        assertThat(trip.back()).isEmpty();
    }

    @Test
    @DisplayName("a crop right beside it is worked without a step")
    void besideItNoWalk() {
        TripRule.Trip trip = rule.plan(HOME, new Work.Harvest(at(1, 0)));
        assertThat(trip.out()).isEmpty();
        assertThat(trip.back()).isEmpty();
    }

    @Test
    @DisplayName("it walks at a steady pace, and no single step is longer than the client can slide")
    void pace() {
        TripRule.Trip trip = rule.plan(HOME, new Work.Harvest(at(5, 5)));
        double distance = Math.hypot(5, 5) - TripRule.REACH;
        int walked = trip.out().stream().mapToInt(TripRule.Leg::ticks).sum();
        assertThat(walked).isEqualTo((int) Math.ceil(distance / TripRule.BLOCKS_PER_SECOND * 20));
        assertThat(trip.out()).allSatisfy(leg -> assertThat(leg.ticks()).isBetween(1, TripRule.LONGEST_STEP));
    }

    @Test
    @DisplayName("an axe takes more strokes than a hoe; the harvest lands on the last one")
    void strokes() {
        TripRule.Trip wheat = rule.plan(HOME, new Work.Harvest(at(2, 0)));
        TripRule.Trip tree = rule.plan(HOME, new Work.Fell(at(2, 0), List.of(at(2, 0)), List.of(), Material.OAK_SAPLING));
        assertThat(tree.strokes()).isGreaterThan(wheat.strokes());
        int walked = wheat.out().stream().mapToInt(TripRule.Leg::ticks).sum();
        assertThat(wheat.impact()).isEqualTo(walked + (wheat.strokes() - 1) * TripRule.STROKE_TICKS + TripRule.HIT_AT);
        assertThat(wheat.total()).isGreaterThan(wheat.impact());
    }

    @Test
    @DisplayName("a shepherd breeding or picking up only bends once")
    void oneMotion() {
        assertThat(rule.plan(HOME, new Work.PickUp(at(2, 0), UUID.randomUUID())).strokes()).isEqualTo(1);
        assertThat(rule.plan(HOME, new Work.Breed(at(2, 0), UUID.randomUUID(), UUID.randomUUID(), Material.WHEAT))
                .strokes()).isEqualTo(1);
    }

    @Test
    @DisplayName("every tier's longest trip, to the far corner and back with an axe, is over before its next turn")
    void fitsTheInterval() {
        for (Rarity tier : Rarity.values()) {
            TierStats stats = TierStats.of(tier);
            int r = stats.radius();
            TripRule.Trip trip = rule.plan(HOME, new Work.Fell(at(r, r), List.of(at(r, r)), List.of(),
                    Material.OAK_SAPLING));
            assertThat(trip.total()).as(tier.name()).isLessThan(stats.intervalSeconds() * 20);
        }
    }
}
