package de.raindancer.modules.minions.rules;

import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Field;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Work;
import org.bukkit.Material;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The next piece of block work around a minion, nearest first: a grown crop, cane above its bottom piece, a melon on
 * its stem, a tree that grew. Shepherds work animals and ask {@link ShepherdRule}.
 */
public final class WorkRule implements IMinionsRule {

    public static final Set<Material> CROPS = Set.of(Material.WHEAT, Material.CARROTS, Material.POTATOES,
            Material.BEETROOTS, Material.NETHER_WART);
    public static final Set<Material> COLUMNS = Set.of(Material.SUGAR_CANE, Material.BAMBOO, Material.CACTUS);
    public static final Set<Material> GROUND = Set.of(Material.DIRT, Material.GRASS_BLOCK, Material.PODZOL,
            Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.MUD, Material.MOSS_BLOCK, Material.MYCELIUM);
    /** A felled "tree" bigger than this is somebody's build. */
    static final int MOST_LOGS = 160;
    private static final int TALLEST_COLUMN = 16;
    private static final int TREE_HEIGHT = 32;

    public Optional<Work> next(Job job, Spot centre, int radius, Field field) {
        if (job == Job.SHEPHERD) {
            return Optional.empty();
        }
        for (int[] offset : around(radius)) {
            for (int dy = -1; dy <= 1; dy++) {
                Spot at = centre.offset(offset[0], dy, offset[1]);
                Optional<Work> work = switch (job) {
                    case FARMER -> crop(at, field);
                    case HARVESTER -> harvest(at, field);
                    case LUMBERJACK -> tree(at, centre, radius, field);
                    case SHEPHERD -> Optional.empty();
                };
                if (work.isPresent()) {
                    return work;
                }
            }
        }
        return Optional.empty();
    }

    /** Every column within the square radius but the minion's own, nearest first. */
    public static List<int[]> around(int radius) {
        List<int[]> offsets = new ArrayList<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx != 0 || dz != 0) {
                    offsets.add(new int[]{dx, dz});
                }
            }
        }
        offsets.sort(Comparator.<int[]>comparingInt(o -> o[0] * o[0] + o[1] * o[1])
                .thenComparingInt(o -> o[0]).thenComparingInt(o -> o[1]));
        return offsets;
    }

    private static Material at(Field field, Spot spot) {
        return field.type(spot.x(), spot.y(), spot.z());
    }

    private Optional<Work> crop(Spot at, Field field) {
        return CROPS.contains(at(field, at)) && field.ripe(at.x(), at.y(), at.z())
                ? Optional.of(new Work.Harvest(at)) : Optional.empty();
    }

    private Optional<Work> harvest(Spot at, Field field) {
        Material type = at(field, at);
        if (type == Material.MELON || type == Material.PUMPKIN) {
            Material stem = type == Material.MELON ? Material.ATTACHED_MELON_STEM : Material.ATTACHED_PUMPKIN_STEM;
            for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (at(field, at.offset(side[0], 0, side[1])) == stem) {
                    return Optional.of(new Work.Cut(at, List.of(at)));
                }
            }
            return Optional.empty();
        }
        if (!COLUMNS.contains(type) || at(field, at.offset(0, -1, 0)) == type) {
            return Optional.empty();
        }
        List<Spot> pieces = new ArrayList<>();
        for (int up = 1; up <= TALLEST_COLUMN && at(field, at.offset(0, up, 0)) == type; up++) {
            pieces.addFirst(at.offset(0, up, 0));
        }
        return pieces.isEmpty() ? Optional.empty() : Optional.of(new Work.Cut(at, List.copyOf(pieces)));
    }

    private Optional<Work> tree(Spot base, Spot centre, int radius, Field field) {
        Material log = at(field, base);
        if (!isLog(log) || !GROUND.contains(at(field, base.offset(0, -1, 0)))) {
            return Optional.empty();
        }
        int reach = radius + 5;
        Set<Spot> seen = new HashSet<>();
        Deque<Spot> open = new ArrayDeque<>(List.of(base));
        seen.add(base);
        boolean leafy = false;
        while (!open.isEmpty()) {
            Spot spot = open.poll();
            if (seen.size() > MOST_LOGS) {
                return Optional.empty();
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Spot next = spot.offset(dx, dy, dz);
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) == 1
                                && field.naturalLeaves(next.x(), next.y(), next.z())) {
                            leafy = true;
                        }
                        if (seen.contains(next) || next.y() < base.y() || next.y() > base.y() + TREE_HEIGHT
                                || Math.abs(next.x() - centre.x()) > reach || Math.abs(next.z() - centre.z()) > reach
                                || at(field, next) != log) {
                            continue;
                        }
                        seen.add(next);
                        open.add(next);
                    }
                }
            }
        }
        if (!leafy) {
            return Optional.empty();
        }
        List<Spot> logs = new ArrayList<>(seen);
        logs.sort(Comparator.comparingInt(Spot::y).reversed().thenComparingInt(Spot::x).thenComparingInt(Spot::z));
        List<Spot> plantAt = logs.stream().filter(spot -> GROUND.contains(at(field, spot.offset(0, -1, 0))))
                .sorted(Comparator.comparingInt(Spot::x).thenComparingInt(Spot::z)).toList();
        Material sapling = saplingOf(log);
        return Optional.of(new Work.Fell(base, List.copyOf(logs), sapling == null ? List.of() : plantAt, sapling));
    }

    public static boolean isLog(Material type) {
        return type.name().endsWith("_LOG") && !type.name().startsWith("STRIPPED_");
    }

    /** The sapling a log's tree grows from, or null for one that has none. */
    public static Material saplingOf(Material log) {
        String wood = log.name().substring(0, log.name().length() - "_LOG".length());
        return wood.equals("MANGROVE") ? Material.MANGROVE_PROPAGULE : Material.matchMaterial(wood + "_SAPLING");
    }
}
