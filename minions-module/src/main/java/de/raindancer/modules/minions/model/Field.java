package de.raindancer.modules.minions.model;

import org.bukkit.Material;

/** The blocks around a minion, as the rules see them: a world on a server, or a map in a test. */
public interface Field {

    Material type(int x, int y, int z);

    /** Whether the crop there is fully grown; false for anything that is not a crop. */
    boolean ripe(int x, int y, int z);

    /** Whether the leaves there grew with their tree, rather than being placed by somebody. */
    boolean naturalLeaves(int x, int y, int z);
}
