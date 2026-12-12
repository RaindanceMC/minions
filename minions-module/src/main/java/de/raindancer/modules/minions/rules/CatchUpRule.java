package de.raindancer.modules.minions.rules;

import de.raindancer.modules.minions.model.TierStats;
import org.bukkit.Material;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What a minion would have gathered while nobody was near and its chunk slept: every plant or animal it tends grown
 * as often as the time allows, never more often than the minion works, and never longer than its tier's cap.
 *
 * <p>The survey's keys are what is growing: a crop ({@code WHEAT}), a melon or pumpkin stem ({@code MELON}), the
 * bottom piece of a column ({@code SUGAR_CANE}), a tree's bottom log ({@code SPRUCE_LOG}), a sheep's wool
 * ({@code BLACK_WOOL}) or a chicken ({@code CHICKEN}).
 */
public final class CatchUpRule implements IMinionsRule {

    private record Source(int growMinutes, Map<Material, Double> each) {
    }

    private static final Map<String, Source> SOURCES = new LinkedHashMap<>();

    static {
        SOURCES.put("WHEAT", new Source(25, Map.of(Material.WHEAT, 1.0, Material.WHEAT_SEEDS, 0.7)));
        SOURCES.put("CARROTS", new Source(25, Map.of(Material.CARROT, 1.7)));
        SOURCES.put("POTATOES", new Source(25, Map.of(Material.POTATO, 1.7)));
        SOURCES.put("BEETROOTS", new Source(25, Map.of(Material.BEETROOT, 1.0, Material.BEETROOT_SEEDS, 0.7)));
        SOURCES.put("NETHER_WART", new Source(35, Map.of(Material.NETHER_WART, 2.0)));
        SOURCES.put("MELON", new Source(15, Map.of(Material.MELON_SLICE, 5.0)));
        SOURCES.put("PUMPKIN", new Source(15, Map.of(Material.PUMPKIN, 1.0)));
        SOURCES.put("SUGAR_CANE", new Source(36, Map.of(Material.SUGAR_CANE, 2.0)));
        SOURCES.put("BAMBOO", new Source(20, Map.of(Material.BAMBOO, 3.0)));
        SOURCES.put("CACTUS", new Source(36, Map.of(Material.CACTUS, 2.0)));
        SOURCES.put("CHICKEN", new Source(8, Map.of(Material.EGG, 1.0)));
    }

    private static Source source(String key) {
        Source known = SOURCES.get(key);
        if (known != null) {
            return known;
        }
        Material material = Material.matchMaterial(key);
        if (material != null && WorkRule.isLog(material)) {
            return new Source(60, Map.of(material, 5.0));
        }
        if (material != null && material.name().endsWith("_WOOL")) {
            return new Source(10, Map.of(material, 2.0));
        }
        return null;
    }

    public Map<Material, Integer> gathered(Map<String, Integer> survey, long awayMillis, TierStats stats) {
        double minutes = Math.min(awayMillis, stats.catchUpHours() * 3_600_000L) / 60_000.0;
        if (minutes <= 0) {
            return Map.of();
        }
        Map<Source, Double> harvests = new LinkedHashMap<>();
        double total = 0;
        for (Map.Entry<String, Integer> entry : new java.util.TreeMap<>(survey).entrySet()) {
            Source source = source(entry.getKey());
            if (source == null || entry.getValue() <= 0) {
                continue;
            }
            double times = Math.floor(entry.getValue() * minutes / source.growMinutes());
            harvests.merge(source, times, Double::sum);
            total += times;
        }
        double pace = Math.floor(minutes * 60 / stats.intervalSeconds());
        double scale = total > pace ? pace / total : 1.0;
        Map<Material, Integer> got = new EnumMap<>(Material.class);
        harvests.forEach((source, times) -> source.each().forEach((drop, each) -> {
            int amount = (int) Math.floor(times * scale * each + 1e-9);
            if (amount > 0) {
                got.merge(drop, amount, Integer::sum);
            }
        }));
        return got;
    }
}
