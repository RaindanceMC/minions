package de.raindancer.modules.minions.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.store.MinionStore;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Every placed minion, in memory and on disk. Changes go through {@link #change}, so two region threads working two
 * minions never lose each other's writes; {@link #saveIfChanged} writes them out.
 */
public final class MinionService implements IMinionsService {

    private final Map<UUID, Minion> minions = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> bought = new ConcurrentHashMap<>();
    private final Map<String, Set<UUID>> chunks = new ConcurrentHashMap<>();
    private final MinionStore store;
    private final PlacementRule rule;
    private final LogChannel log;
    private volatile MinionsSettings settings;
    private volatile boolean changed;

    public MinionService(MinionStore store, PlacementRule rule, LogChannel log, MinionsSettings settings) {
        this.store = store;
        this.rule = rule;
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(MinionsSettings settings) {
        this.settings = settings;
    }

    public MinionsSettings settings() {
        return settings;
    }

    /** @param now the time the server started: the time it was stopped is not made up for */
    public void load(long now) {
        MinionStore.Contents contents = store.read(problem -> log.warn("A minion could not be read: {}", problem));
        minions.clear();
        chunks.clear();
        bought.clear();
        long down = contents.stoppedAt() > 0 ? Math.max(0, now - contents.stoppedAt()) : 0;
        contents.minions().forEach(minion -> add(down > 0 && minion.lastWorked() > 0
                ? minion.withLastWorked(minion.lastWorked() + down) : minion));
        changed = down > 0;
        bought.putAll(contents.boughtSlots());
    }

    /** What reading the store again changed: minions gone from it, standing somewhere else now, or new in it. */
    public record Reread(List<UUID> gone, List<UUID> moved, List<UUID> added) {
    }

    /**
     * Reads the store again after somebody else wrote it, an owner's {@code /documents import}: what it says now is
     * what is. A save pending from before is dropped, it would undo the edit.
     */
    public synchronized Reread reread() {
        MinionStore.Contents contents = store.read(problem -> log.warn("A minion could not be read: {}", problem));
        Map<UUID, Minion> before = Map.copyOf(minions);
        minions.clear();
        chunks.clear();
        contents.minions().forEach(this::add);
        bought.clear();
        bought.putAll(contents.boughtSlots());
        changed = false;
        List<UUID> gone = before.keySet().stream().filter(id -> !minions.containsKey(id)).toList();
        List<UUID> moved = minions.values().stream().filter(now -> before.containsKey(now.id())
                && !before.get(now.id()).spot().equals(now.spot())).map(Minion::id).toList();
        List<UUID> added = minions.keySet().stream().filter(id -> !before.containsKey(id)).toList();
        return new Reread(gone, moved, added);
    }

    /** Writes everything out when something changed since the last write. Safe to call from any thread. */
    public synchronized void saveIfChanged() {
        if (!changed) {
            return;
        }
        changed = false;
        write(0);
    }

    /** The last write, when the server stops: remembers when, so the downtime is not made up for. */
    public synchronized void saveStopped(long now) {
        changed = false;
        write(now);
    }

    private void write(long stoppedAt) {
        if (!store.write(new MinionStore.Contents(List.copyOf(minions.values()), Map.copyOf(bought), stoppedAt))) {
            changed = true;
            log.warn("minions.yml could not be written; trying again shortly.");
        }
    }

    public List<Minion> all() {
        return List.copyOf(minions.values());
    }

    public Optional<Minion> get(UUID id) {
        return Optional.ofNullable(minions.get(id));
    }

    public List<Minion> ownedBy(UUID owner) {
        return minions.values().stream().filter(minion -> minion.owner().equals(owner))
                .sorted(Comparator.comparing((Minion minion) -> minion.job().ordinal())
                        .thenComparing(minion -> -minion.tier().step()).thenComparing(Minion::id))
                .toList();
    }

    public boolean taken(Spot spot) {
        return minions.values().stream().anyMatch(minion -> minion.spot().equals(spot));
    }

    /** Asked on every chunk load, so it looks in an index rather than at every minion. */
    public List<Minion> inChunk(String world, int chunkX, int chunkZ) {
        Set<UUID> here = chunks.get(chunkKey(world, chunkX, chunkZ));
        if (here == null || here.isEmpty()) {
            return List.of();
        }
        return here.stream().map(minions::get).filter(java.util.Objects::nonNull).toList();
    }

    private static String chunkKey(String world, int chunkX, int chunkZ) {
        return world + ":" + chunkX + ":" + chunkZ;
    }

    private static String chunkKey(Minion minion) {
        return chunkKey(minion.spot().world(), minion.spot().x() >> 4, minion.spot().z() >> 4);
    }

    public int bought(UUID player) {
        return bought.getOrDefault(player, 0);
    }

    public int slots(UUID player) {
        return rule.slots(settings.slots(), bought(player), settings.mostSlots());
    }

    public void addSlot(UUID player) {
        bought.merge(player, 1, Integer::sum);
        changed = true;
    }

    public void add(Minion minion) {
        minions.put(minion.id(), minion);
        chunks.computeIfAbsent(chunkKey(minion), key -> ConcurrentHashMap.newKeySet()).add(minion.id());
        changed = true;
    }

    public Optional<Minion> remove(UUID id) {
        Minion gone = minions.remove(id);
        if (gone != null) {
            Set<UUID> here = chunks.get(chunkKey(gone));
            if (here != null) {
                here.remove(id);
            }
        }
        changed |= gone != null;
        return Optional.ofNullable(gone);
    }

    /** @return the minion as changed, or empty when it is gone */
    public Optional<Minion> change(UUID id, UnaryOperator<Minion> change) {
        Minion after = minions.computeIfPresent(id, (key, minion) -> change.apply(minion));
        changed |= after != null;
        return Optional.ofNullable(after);
    }
}
