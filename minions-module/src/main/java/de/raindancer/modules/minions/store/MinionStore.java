package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.data.store.YamlStore;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Minion;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/** Every placed minion and every bought slot, in {@code minions.yml}. */
public final class MinionStore {

    /** @param stoppedAt epoch millis the server stopped cleanly, 0 when it is running or crashed */
    public record Contents(List<Minion> minions, Map<UUID, Integer> boughtSlots, long stoppedAt) {
    }

    private final YamlStore store;

    public MinionStore(Path folder) {
        this.store = new YamlStore(folder.resolve("minions.yml"));
    }

    /** Runs {@code listener} when somebody else writes the minions, an owner importing an edit; not on our own writes. */
    public de.raindancer.core.platform.network.NetworkBus.Subscription onChange(Runnable listener) {
        return store.onChange(listener);
    }

    /** @param problems told about every entry that could not be read, which is then left out */
    public Contents read(Consumer<String> problems) {
        YamlConfiguration yaml = store.read();
        List<Minion> minions = new ArrayList<>();
        ConfigurationSection section = yaml.getConfigurationSection("minions");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                ConfigurationSection entry = section.getConfigurationSection(key);
                try {
                    minions.add(minion(UUID.fromString(key), entry));
                } catch (RuntimeException unreadable) {
                    problems.accept("minion " + key + ": " + unreadable.getMessage());
                }
            }
        }
        Map<UUID, Integer> slots = new HashMap<>();
        ConfigurationSection bought = yaml.getConfigurationSection("slots");
        if (bought != null) {
            for (String key : bought.getKeys(false)) {
                try {
                    slots.put(UUID.fromString(key), Math.max(0, bought.getInt(key)));
                } catch (IllegalArgumentException unreadable) {
                    problems.accept("slots of " + key + ": not a player id");
                }
            }
        }
        return new Contents(minions, slots, yaml.getLong("stopped-at"));
    }

    private static Minion minion(UUID id, ConfigurationSection entry) {
        if (entry == null) {
            throw new IllegalArgumentException("empty");
        }
        Job job = Job.parse(entry.getString("job")).orElseThrow(() -> new IllegalArgumentException("unknown job"));
        Rarity tier = Rarity.parse(entry.getString("tier")).orElseThrow(() ->
                new IllegalArgumentException("unknown tier"));
        Spot spot = new Spot(entry.getString("world", "world"), entry.getInt("x"), entry.getInt("y"),
                entry.getInt("z"));
        Map<Material, Integer> stored = new EnumMap<>(Material.class);
        ConfigurationSection items = entry.getConfigurationSection("stored");
        if (items != null) {
            for (String name : items.getKeys(false)) {
                Material material = Material.matchMaterial(name);
                if (material != null) {
                    stored.put(material, items.getInt(name));
                }
            }
        }
        return new Minion(id, UUID.fromString(entry.getString("owner", "")), job, tier, spot,
                (float) entry.getDouble("yaw"), stored, entry.getLong("last-worked"));
    }

    public boolean write(Contents contents) {
        return store.write(yaml -> {
            for (Minion minion : contents.minions()) {
                String path = "minions." + minion.id();
                yaml.set(path + ".owner", minion.owner().toString());
                yaml.set(path + ".job", minion.job().id());
                yaml.set(path + ".tier", minion.tier().id());
                yaml.set(path + ".world", minion.spot().world());
                yaml.set(path + ".x", minion.spot().x());
                yaml.set(path + ".y", minion.spot().y());
                yaml.set(path + ".z", minion.spot().z());
                yaml.set(path + ".yaw", (double) minion.yaw());
                yaml.set(path + ".last-worked", minion.lastWorked());
                minion.stored().forEach((material, amount) ->
                        yaml.set(path + ".stored." + material.name(), amount));
            }
            contents.boughtSlots().forEach((player, slots) -> yaml.set("slots." + player, slots));
            if (contents.stoppedAt() > 0) {
                yaml.set("stopped-at", contents.stoppedAt());
            }
        });
    }
}
