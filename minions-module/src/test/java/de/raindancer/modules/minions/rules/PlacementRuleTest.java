package de.raindancer.modules.minions.rules;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class PlacementRuleTest {

    private final PlacementRule rule = new PlacementRule();

    @Test
    @DisplayName("refuses without a free slot, on foreign ground, on a taken block and without room")
    void refusals() {
        assertThat(rule.refusal(2, 3, true, false, true)).isEmpty();
        assertThat(rule.refusal(3, 3, true, false, true)).contains("no-slot");
        assertThat(rule.refusal(0, 3, false, false, true)).contains("not-yours");
        assertThat(rule.refusal(0, 3, true, true, true)).contains("taken");
        assertThat(rule.refusal(0, 3, true, false, false)).contains("no-room");
    }

    @Test
    @DisplayName("slots: the base plus bought ones, never over the most; each bought slot costs more")
    void slots() {
        assertThat(rule.slots(3, 2, 10)).isEqualTo(5);
        assertThat(rule.slots(3, 20, 10)).isEqualTo(10);
        assertThat(rule.mayBuySlot(3, 7, 10)).isFalse();
        assertThat(rule.slotPrice(5_000, 0)).isEqualTo(5_000);
        assertThat(rule.slotPrice(5_000, 2)).isEqualTo(15_000);
    }

    @Test
    @DisplayName("a minion in the wild works the wild; one in a claim only where its owner may break")
    void reach() {
        assertThat(rule.mayTouch(true, Optional.empty())).isTrue();
        assertThat(rule.mayTouch(false, Optional.empty())).isFalse();
        assertThat(rule.mayTouch(false, Optional.of(true))).isTrue();
        assertThat(rule.mayTouch(true, Optional.of(false))).isFalse();
    }
}
