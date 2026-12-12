package de.raindancer.modules.minions.rules;

import de.raindancer.core.content.Rarity;
import de.raindancer.modules.minions.model.TierStats;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CatchUpRuleTest {

    private final CatchUpRule rule = new CatchUpRule();
    private static final TierStats COMMON = TierStats.of(Rarity.COMMON);

    @Test
    @DisplayName("ten wheat plants for fifty minutes grow twice: twenty wheat and fourteen seeds")
    void wheat() {
        Map<Material, Integer> got = rule.gathered(Map.of("WHEAT", 10), Duration.ofMinutes(50).toMillis(), COMMON);
        assertThat(got).containsEntry(Material.WHEAT, 20).containsEntry(Material.WHEAT_SEEDS, 14);
    }

    @Test
    @DisplayName("a week away counts only as long as the tier's catch-up cap")
    void capped() {
        Map<Material, Integer> week = rule.gathered(Map.of("WHEAT", 10), Duration.ofDays(7).toMillis(), COMMON);
        Map<Material, Integer> cap = rule.gathered(Map.of("WHEAT", 10), Duration.ofHours(2).toMillis(), COMMON);
        assertThat(week).isEqualTo(cap);
    }

    @Test
    @DisplayName("never faster than the minion works: one harvest per interval")
    void paced() {
        Map<Material, Integer> got = rule.gathered(Map.of("WHEAT", 1000), Duration.ofMinutes(30).toMillis(), COMMON);
        assertThat(got.get(Material.WHEAT)).isEqualTo(60);
    }

    @Test
    @DisplayName("trees give their own logs, sheep their own wool, and unknown sources nothing")
    void sources() {
        Map<Material, Integer> got = rule.gathered(Map.of("SPRUCE_LOG", 2, "BLACK_WOOL", 1, "STONE", 9),
                Duration.ofHours(1).toMillis(), COMMON);
        assertThat(got).containsEntry(Material.SPRUCE_LOG, 10).containsEntry(Material.BLACK_WOOL, 12)
                .doesNotContainKey(Material.STONE);
    }

    @Test
    @DisplayName("a moment away is nothing")
    void nothing() {
        assertThat(rule.gathered(Map.of("WHEAT", 10), 0, COMMON)).isEmpty();
    }
}
