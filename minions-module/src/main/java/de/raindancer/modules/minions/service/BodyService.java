package de.raindancer.modules.minions.service;

import de.raindancer.core.world.figure.Animation;
import de.raindancer.core.world.figure.Figure;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.MinionBody;
import de.raindancer.modules.minions.store.MinionsPack;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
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
    /** How far off it notices a player and turns its head to them. */
    private static final double LOOK_RANGE = 8;

    public BodyService(Plugin plugin) {
        this.plugin = plugin;
        this.tag = new NamespacedKey(MinionsPack.NAMESPACE, "minion");
    }

    private volatile boolean bedrock = MinionsSettings.DEFAULTS.bedrock();

    @Override
    public void settings(MinionsSettings settings) {
        bedrock = settings.bedrock();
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
        if (bedrock) {
            figure.forBedrock(MinionsPack.bedrockLooks());
        }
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

    /** Walks one leg of a trip, its arms out if it carries something. */
    public void walk(UUID minion, double x, double z, float yaw, int ticks, boolean carrying) {
        Figure figure = live(minion);
        if (figure == null) {
            return;
        }
        Location to = figure.location();
        to.setX(x);
        to.setZ(z);
        to.setYaw(yaw);
        figure.play(carrying ? MinionBody.CARRY_WALK : MinionBody.WALK);
        figure.moveTo(to, ticks);
    }

    /** Stands still where it is, breathing, its arms out if it carries something. */
    public void stand(UUID minion, boolean carrying) {
        Figure figure = live(minion);
        if (figure != null) {
            figure.play(carrying ? MinionBody.CARRY : MinionBody.IDLE);
        }
    }

    /** Turns on the spot to {@code yaw}. */
    public void face(UUID minion, float yaw, int ticks) {
        Figure figure = live(minion);
        if (figure != null && Float.compare(figure.location().getYaw(), yaw) != 0) {
            Location turned = figure.location();
            turned.setYaw(yaw);
            figure.moveTo(turned, ticks);
        }
    }

    /** Loops {@code animation} from now on, in place of what it was doing. */
    public void play(UUID minion, Animation animation) {
        Figure figure = live(minion);
        if (figure != null) {
            figure.play(animation);
        }
    }

    /** One move on top of what it is doing: a stroke, a bend, putting something down. */
    public void act(UUID minion, Animation move) {
        Figure figure = live(minion);
        if (figure != null) {
            figure.act(move);
        }
    }

    /** Shows {@code item} held in front of it; {@code null} for empty hands. */
    public void hold(UUID minion, Material item) {
        Figure figure = live(minion);
        if (figure == null) {
            return;
        }
        if (item == null || item.isAir()) {
            figure.undress(MinionBody.HELD);
        } else {
            figure.dress(MinionBody.HELD, item.getKey().toString());
        }
    }

    /** Where it stands now, which on a trip is not its spot. */
    public Optional<Location> where(UUID minion) {
        Figure figure = live(minion);
        return figure == null ? Optional.empty() : Optional.of(figure.location());
    }

    /**
     * Idle with nothing to do: follows the nearest player in sight with its head, and now and then scratches its
     * head, leans on its tool or looks about. {@code gesture} is the dice for that, so the caller decides how often.
     */
    public void idle(UUID minion, boolean gesture) {
        Figure figure = live(minion);
        if (figure == null || figure.acting()) {
            return;
        }
        Location at = figure.location();
        Location eye = at.clone().add(0, MinionBody.HEIGHT * 0.8, 0);
        Player nearest = null;
        double best = LOOK_RANGE * LOOK_RANGE;
        for (Player player : at.getNearbyPlayers(LOOK_RANGE)) {
            double d = player.getEyeLocation().distanceSquared(eye);
            if (d < best && !player.isInvisible()) {
                best = d;
                nearest = player;
            }
        }
        if (nearest == null) {
            figure.play(MinionBody.IDLE);
        } else {
            org.bukkit.util.Vector to = nearest.getEyeLocation().toVector().subtract(eye.toVector());
            float yaw = (float) Math.toDegrees(Math.atan2(-to.getX(), to.getZ()));
            float pitch = (float) -Math.toDegrees(Math.atan2(to.getY(), Math.hypot(to.getX(), to.getZ())));
            figure.play(MinionBody.idleLooking(at.getYaw(), yaw, pitch));
        }
        if (gesture) {
            List<Animation> moves = MinionBody.GESTURES;
            figure.act(moves.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(moves.size())));
        }
    }

    private Figure live(UUID minion) {
        Figure figure = figures.get(minion);
        return figure != null && figure.alive() ? figure : null;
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
