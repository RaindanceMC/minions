package de.raindancer.modules.minions.model;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.world.safety.Spot;
import org.bukkit.Material;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * One placed minion: whose it is, what it does, where it stands and what it holds.
 *
 * @param spot       the block it stands in
 * @param yaw        the way it faces, as an entity's yaw
 * @param stored     what it gathered and nobody collected yet
 * @param lastWorked epoch millis of its last piece of work, or of the moment its chunk was last unloaded
 */
public record Minion(UUID id, UUID owner, Job job, Rarity tier, Spot spot, float yaw, Map<Material, Integer> stored,
                     long lastWorked) {

    public Minion {
        EnumMap<Material, Integer> copy = new EnumMap<>(Material.class);
        stored.forEach((material, amount) -> {
            if (amount != null && amount > 0) {
                copy.put(material, amount);
            }
        });
        stored = Collections.unmodifiableMap(copy);
    }

    public TierStats stats() {
        return TierStats.of(tier);
    }

    public int storedCount() {
        return stored.values().stream().mapToInt(Integer::intValue).sum();
    }

    public boolean full() {
        return storedCount() >= stats().capacity();
    }

    public MinionKind kind() {
        return new MinionKind(job, tier);
    }

    public Minion withTier(Rarity value) {
        return new Minion(id, owner, job, value, spot, yaw, stored, lastWorked);
    }

    public Minion withStored(Map<Material, Integer> value) {
        return new Minion(id, owner, job, tier, spot, yaw, value, lastWorked);
    }

    public Minion withLastWorked(long value) {
        return new Minion(id, owner, job, tier, spot, yaw, stored, value);
    }
}
