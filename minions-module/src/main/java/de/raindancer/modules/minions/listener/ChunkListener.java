package de.raindancer.modules.minions.listener;

import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.service.BodyService;
import de.raindancer.modules.minions.service.MinionService;
import org.bukkit.Chunk;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;

/**
 * A minion stands while its chunk is loaded and sleeps with it; it never keeps a chunk loaded. What it missed
 * asleep it makes up for on its first piece of work after waking.
 */
public final class ChunkListener implements IMinionsListener {

    private final MinionService service;
    private final BodyService bodies;

    public ChunkListener(MinionService service, BodyService bodies) {
        this.service = service;
        this.bodies = bodies;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        for (Minion minion : service.inChunk(chunk.getWorld().getName(), chunk.getX(), chunk.getZ())) {
            bodies.show(minion, chunk.getWorld());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        Chunk chunk = event.getChunk();
        long now = System.currentTimeMillis();
        for (Minion minion : service.inChunk(chunk.getWorld().getName(), chunk.getX(), chunk.getZ())) {
            bodies.hide(minion.id());
            service.change(minion.id(), asleep -> asleep.withLastWorked(now));
        }
    }
}
