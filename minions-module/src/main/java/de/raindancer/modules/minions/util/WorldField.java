package de.raindancer.modules.minions.util;

import de.raindancer.modules.minions.model.Field;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.type.Leaves;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * A world as {@link Field}: blocks in unloaded chunks and blocks the minion may not touch read as air, so neither
 * a chunk is ever loaded for a minion nor a neighbour's claim worked.
 */
public final class WorldField implements Field {

    private final World world;
    private final BiPredicate<Integer, Integer> mayTouch;
    private final Map<Long, Boolean> columns = new HashMap<>();

    /** @param mayTouch asked once per column x, z */
    public WorldField(World world, BiPredicate<Integer, Integer> mayTouch) {
        this.world = world;
        this.mayTouch = mayTouch;
    }

    private Block block(int x, int y, int z) {
        if (y < world.getMinHeight() || y >= world.getMaxHeight() || !world.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        long key = ((long) x << 32) ^ (z & 0xffffffffL);
        if (!columns.computeIfAbsent(key, ignored -> mayTouch.test(x, z))) {
            return null;
        }
        return world.getBlockAt(x, y, z);
    }

    @Override
    public Material type(int x, int y, int z) {
        Block block = block(x, y, z);
        return block == null ? Material.AIR : block.getType();
    }

    @Override
    public boolean ripe(int x, int y, int z) {
        Block block = block(x, y, z);
        return block != null && block.getBlockData() instanceof Ageable crop && crop.getAge() >= crop.getMaximumAge();
    }

    @Override
    public boolean naturalLeaves(int x, int y, int z) {
        Block block = block(x, y, z);
        return block != null && block.getBlockData() instanceof Leaves leaves && !leaves.isPersistent();
    }
}
