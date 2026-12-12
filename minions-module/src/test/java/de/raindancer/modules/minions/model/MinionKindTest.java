package de.raindancer.modules.minions.model;

import de.raindancer.core.content.Rarity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MinionKindTest {

    @Test
    @DisplayName("ids are job-tier, the way /give takes them, and read back")
    void ids() {
        MinionKind kind = new MinionKind(Job.SHEPHERD, Rarity.MYTHIC);
        assertThat(kind.id()).isEqualTo("shepherd-mythic");
        assertThat(MinionKind.parse("shepherd-mythic")).contains(kind);
        assertThat(MinionKind.parse("wizard-rare")).isEmpty();
        assertThat(MinionKind.parse("farmer")).isEmpty();
    }

    @Test
    @DisplayName("each tier works faster, reaches no less far, holds and makes up more, and costs more")
    void ladder() {
        for (Rarity tier : Rarity.values()) {
            tier.next().ifPresent(next -> {
                TierStats now = TierStats.of(tier);
                TierStats better = TierStats.of(next);
                assertThat(better.intervalSeconds()).isLessThan(now.intervalSeconds());
                assertThat(better.radius()).isGreaterThanOrEqualTo(now.radius());
                assertThat(better.storageStacks()).isGreaterThan(now.storageStacks());
                assertThat(better.catchUpHours()).isGreaterThan(now.catchUpHours());
                assertThat(better.price()).isGreaterThan(now.price());
            });
        }
    }
}
