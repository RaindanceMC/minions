package de.raindancer.modules.minions.rules;

import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Work;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class WorkRuleTest {

    private static final Spot HOME = new Spot("world", 0, 64, 0);
    private final WorkRule rule = new WorkRule();

    @Test
    @DisplayName("a farmer takes the nearest grown crop and leaves young ones and other plants alone")
    void farmer() {
        MapField field = new MapField()
                .set(1, 64, 0, Material.WHEAT)
                .ripe(2, 64, 0, Material.CARROTS)
                .ripe(1, 64, 1, Material.POTATOES)
                .ripe(0, 64, 1, Material.SUGAR_CANE);
        Optional<Work> work = rule.next(Job.FARMER, HOME, 2, field);
        assertThat(work).containsInstanceOf(Work.Harvest.class);
        assertThat(work.orElseThrow().target()).isEqualTo(HOME.offset(1, 0, 1));
        assertThat(rule.next(Job.FARMER, HOME, 2, new MapField().set(1, 64, 0, Material.WHEAT))).isEmpty();
    }

    @Test
    @DisplayName("nothing outside the radius, and never the block it stands in")
    void radius() {
        MapField field = new MapField().ripe(3, 64, 0, Material.WHEAT).ripe(0, 64, 0, Material.WHEAT);
        assertThat(rule.next(Job.FARMER, HOME, 2, field)).isEmpty();
        assertThat(rule.next(Job.FARMER, HOME, 3, field)).isPresent();
    }

    @Test
    @DisplayName("a harvester cuts cane above its bottom piece, top down, and a melon only off a stem")
    void harvester() {
        MapField cane = new MapField().set(1, 63, 0, Material.SAND)
                .set(1, 64, 0, Material.SUGAR_CANE).set(1, 65, 0, Material.SUGAR_CANE)
                .set(1, 66, 0, Material.SUGAR_CANE);
        Work.Cut cut = (Work.Cut) rule.next(Job.HARVESTER, HOME, 2, cane).orElseThrow();
        assertThat(cut.pieces()).containsExactly(HOME.offset(1, 2, 0), HOME.offset(1, 1, 0));

        assertThat(rule.next(Job.HARVESTER, HOME, 2, new MapField().set(1, 64, 0, Material.SUGAR_CANE)))
                .as("a single piece stays to grow").isEmpty();
        assertThat(rule.next(Job.HARVESTER, HOME, 2, new MapField().set(1, 64, 0, Material.MELON)))
                .as("a melon somebody placed is not a crop").isEmpty();
        MapField melon = new MapField().set(1, 64, 0, Material.MELON).set(2, 64, 0, Material.ATTACHED_MELON_STEM);
        assertThat(((Work.Cut) rule.next(Job.HARVESTER, HOME, 2, melon).orElseThrow()).pieces())
                .containsExactly(HOME.offset(1, 0, 0));
    }

    @Test
    @DisplayName("a lumberjack fells a tree with its own leaves, top down, and plants a sapling where it stood")
    void lumberjack() {
        MapField tree = new MapField().set(1, 63, 0, Material.GRASS_BLOCK);
        for (int y = 64; y <= 68; y++) {
            tree.set(1, y, 0, Material.BIRCH_LOG);
        }
        tree.set(1, 69, 0, Material.BIRCH_LEAVES);
        Work.Fell fell = (Work.Fell) rule.next(Job.LUMBERJACK, HOME, 2, tree).orElseThrow();
        assertThat(fell.logs()).hasSize(5).first().isEqualTo(HOME.offset(1, 4, 0));
        assertThat(fell.plantAt()).containsExactly(HOME.offset(1, 0, 0));
        assertThat(fell.sapling()).isEqualTo(Material.BIRCH_SAPLING);
    }

    @Test
    @DisplayName("a log wall on dirt, or one with placed leaves, is somebody's house and stays standing")
    void cabin() {
        MapField wall = new MapField().set(1, 63, 0, Material.DIRT);
        for (int y = 64; y <= 66; y++) {
            wall.set(1, y, 0, Material.OAK_LOG);
        }
        assertThat(rule.next(Job.LUMBERJACK, HOME, 2, wall)).isEmpty();
        wall.placedLeaves(1, 67, 0);
        assertThat(rule.next(Job.LUMBERJACK, HOME, 2, wall)).isEmpty();
    }

    @Test
    @DisplayName("a dark oak goes back as four saplings, the only way it grows")
    void darkOak() {
        MapField tree = new MapField();
        for (int[] corner : new int[][]{{1, 0}, {2, 0}, {1, 1}, {2, 1}}) {
            tree.set(corner[0], 63, corner[1], Material.DIRT);
            for (int y = 64; y <= 67; y++) {
                tree.set(corner[0], y, corner[1], Material.DARK_OAK_LOG);
            }
        }
        tree.set(1, 68, 0, Material.DARK_OAK_LEAVES);
        Work.Fell fell = (Work.Fell) rule.next(Job.LUMBERJACK, HOME, 2, tree).orElseThrow();
        assertThat(fell.logs()).hasSize(16);
        assertThat(fell.plantAt()).hasSize(4);
    }
}
