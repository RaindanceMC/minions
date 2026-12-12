package de.raindancer.modules.minions.rules;

import de.raindancer.modules.minions.model.Field;
import org.bukkit.Material;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** A world of a few blocks, air everywhere else. */
final class MapField implements Field {

    private final Map<String, Material> blocks = new HashMap<>();
    private final Set<String> ripe = new HashSet<>();
    private final Set<String> placedLeaves = new HashSet<>();

    private static String key(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    MapField set(int x, int y, int z, Material type) {
        blocks.put(key(x, y, z), type);
        return this;
    }

    MapField ripe(int x, int y, int z, Material crop) {
        set(x, y, z, crop);
        ripe.add(key(x, y, z));
        return this;
    }

    MapField placedLeaves(int x, int y, int z) {
        set(x, y, z, Material.OAK_LEAVES);
        placedLeaves.add(key(x, y, z));
        return this;
    }

    @Override
    public Material type(int x, int y, int z) {
        return blocks.getOrDefault(key(x, y, z), Material.AIR);
    }

    @Override
    public boolean ripe(int x, int y, int z) {
        return ripe.contains(key(x, y, z));
    }

    @Override
    public boolean naturalLeaves(int x, int y, int z) {
        return type(x, y, z).name().endsWith("_LEAVES") && !placedLeaves.contains(key(x, y, z));
    }
}
