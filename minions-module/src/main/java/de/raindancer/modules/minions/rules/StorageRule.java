package de.raindancer.modules.minions.rules;

import org.bukkit.Material;

import java.util.EnumMap;
import java.util.Map;

/** What fits into a minion: everything counts against one capacity, whatever it is. */
public final class StorageRule implements IMinionsRule {

    public record Stored(Map<Material, Integer> stored, Map<Material, Integer> left) {
    }

    public Stored add(Map<Material, Integer> stored, Map<Material, Integer> incoming, int capacity) {
        Map<Material, Integer> into = new EnumMap<>(Material.class);
        into.putAll(stored);
        Map<Material, Integer> left = new EnumMap<>(Material.class);
        int room = Math.max(0, capacity - stored.values().stream().mapToInt(Integer::intValue).sum());
        for (Map.Entry<Material, Integer> entry : new EnumMap<>(incoming).entrySet()) {
            int fits = Math.min(room, entry.getValue());
            if (fits > 0) {
                into.merge(entry.getKey(), fits, Integer::sum);
                room -= fits;
            }
            if (entry.getValue() > fits) {
                left.put(entry.getKey(), entry.getValue() - fits);
            }
        }
        return new Stored(into, left);
    }
}
