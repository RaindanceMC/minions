package de.raindancer.modules.minions.model;

import de.raindancer.core.content.Rarity;

import java.util.Optional;

/** Which minion an item is: its job and tier, written {@code farmer-epic}. */
public record MinionKind(Job job, Rarity tier) {

    public String id() {
        return job.id() + "-" + tier.id();
    }

    public static Optional<MinionKind> parse(String id) {
        if (id == null) {
            return Optional.empty();
        }
        int dash = id.indexOf('-');
        if (dash < 0) {
            return Optional.empty();
        }
        return Job.parse(id.substring(0, dash))
                .flatMap(job -> Rarity.parse(id.substring(dash + 1)).map(tier -> new MinionKind(job, tier)));
    }
}
