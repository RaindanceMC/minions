package de.raindancer.modules.minions.model;

import de.raindancer.core.content.Rarity;

/**
 * What a minion of a tier can do. The ladder is Core's {@link Rarity}, the same one fish and pets climb.
 *
 * @param intervalSeconds between two pieces of work
 * @param radius          blocks around it, sideways, it works in
 * @param storageStacks   how much it holds, in stacks of 64
 * @param catchUpHours    the most time it makes up for while nobody was near
 * @param price           Drachma to buy one at this tier, or to upgrade one to it
 */
public record TierStats(Rarity tier, int intervalSeconds, int radius, int storageStacks, int catchUpHours,
                        long price) {

    public static TierStats of(Rarity tier) {
        return switch (tier) {
            case COMMON -> new TierStats(tier, 30, 2, 3, 2, 1_000);
            case UNCOMMON -> new TierStats(tier, 26, 3, 5, 3, 2_500);
            case RARE -> new TierStats(tier, 22, 3, 8, 4, 7_500);
            case EPIC -> new TierStats(tier, 18, 4, 12, 6, 20_000);
            case LEGENDARY -> new TierStats(tier, 14, 4, 18, 8, 50_000);
            case MYTHIC -> new TierStats(tier, 10, 5, 27, 12, 120_000);
        };
    }

    public int capacity() {
        return storageStacks * 64;
    }
}
