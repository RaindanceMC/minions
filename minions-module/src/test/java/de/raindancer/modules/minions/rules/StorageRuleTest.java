package de.raindancer.modules.minions.rules;

import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class StorageRuleTest {

    private final StorageRule rule = new StorageRule();

    @Test
    @DisplayName("fills up to the capacity and says what did not fit")
    void fills() {
        StorageRule.Stored result = rule.add(Map.of(Material.WHEAT, 60), Map.of(Material.WHEAT, 3,
                Material.WHEAT_SEEDS, 5), 64);
        assertThat(result.stored().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(64);
        assertThat(result.left().values().stream().mapToInt(Integer::intValue).sum()).as("nothing is lost")
                .isEqualTo(4);
        assertThat(result.stored().get(Material.WHEAT)).isGreaterThanOrEqualTo(60);
    }

    @Test
    @DisplayName("a full minion takes nothing")
    void full() {
        assertThat(rule.add(Map.of(Material.CARROT, 64), Map.of(Material.CARROT, 2), 64).left())
                .containsEntry(Material.CARROT, 2);
    }
}
