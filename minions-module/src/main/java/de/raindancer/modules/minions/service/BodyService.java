package de.raindancer.modules.minions.service;

import de.raindancer.core.world.figure.Figure;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.MinionBody;
import de.raindancer.modules.minions.store.MinionsPack;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The minions one can see: a figure while its chunk is loaded, nothing otherwise. The figures are never saved with
 * the chunk; minions.yml is what remembers a minion, so a crash leaves no orphaned bodies standing.
 * Every call here runs on the region thread of the minion's spot.
 */
public final class BodyService implements IMinionsService {

    public static final String WORKING = "working";
    public static final String IDLE = "hungry";
    public static final String FULL = "full";

    private final Plugin plugin;
    private final NamespacedKey tag;
    private final Map<UUID, Figure> figures = new ConcurrentHashMap<>();
    private final Map<UUID, String> stars = new ConcurrentHashMap<>();

    public BodyService(Plugin plugin) {
        this.plugin = plugin;
        this.tag = new NamespacedKey(MinionsPack.NAMESPACE, "minion");
    }

    @Override
    public void settings(MinionsSettings settings) {
        // A body looks the same whatever the settings say.
    }

    public static Location location(World world, Spot spot, float yaw) {
        return new Location(world, spot.centreX(), spot.y(), spot.centreZ(), yaw, 0);
    }

    public void show(Minion minion, World world) {
        hide(minion.id());
        String star = minion.full() ? FULL : WORKING;
        Figure figure = Figure.spawn(plugin, location(world, minion.spot(), minion.yaw()),
                MinionBody.model(minion.job(), minion.tier(), star), tag, minion.id().toString(),
                MinionBody.WIDTH, MinionBody.HEIGHT);
        figure.play(MinionBody.IDLE);
        figures.put(minion.id(), figure);
        stars.put(minion.id(), star);
    }

    public void hide(UUID minion) {
        Figure figure = figures.remove(minion);
        stars.remove(minion);
        if (figure != null) {
            figure.remove();
        }
    }

    /** On stopping. Under Folia an entity elsewhere cannot be touched from here; it is unsaved and goes with its chunk. */
    public void hideAll() {
        for (UUID minion : Set.copyOf(figures.keySet())) {
            try {
                hide(minion);
            } catch (RuntimeException otherRegion) {
                figures.remove(minion);
            }
        }
    }

    /** Whether a body was put up and not taken down; safe from any thread, unlike {@link #shown}. */
    public boolean standing(UUID minion) {
        return figures.containsKey(minion);
    }

    /** On the minion's region thread only. */
    public boolean shown(UUID minion) {
        Figure figure = figures.get(minion);
        return figure != null && figure.alive();
    }

    /** Turns to where it works and swings its tool. */
    public void work(UUID minion, Spot target) {
        Figure figure = figures.get(minion);
        if (figure == null || !figure.alive()) {
            return;
        }
        Location at = figure.location();
        double dx = target.centreX() - at.getX();
        double dz = target.centreZ() - at.getZ();
        if (dx * dx + dz * dz > 0.01) {
            at.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
            figure.moveTo(at, 4);
        }
        figure.act(MinionBody.SWING);
    }

    /** {@link #WORKING}, {@link #IDLE} or {@link #FULL}: the star above its head. */
    public void star(UUID minion, String state) {
        Figure figure = figures.get(minion);
        if (figure == null || state.equals(stars.get(minion))) {
            return;
        }
        stars.put(minion, state);
        figure.dress("star", MinionsPack.starModel(state));
    }

    /** The minion a clicked hitbox belongs to. */
    public Optional<UUID> minionOf(Entity entity) {
        String id = entity.getPersistentDataContainer().get(tag, PersistentDataType.STRING);
        if (id == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException notOurs) {
            return Optional.empty();
        }
    }
}
