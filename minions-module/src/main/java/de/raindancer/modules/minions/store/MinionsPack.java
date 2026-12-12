package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.content.pack.JarPack;
import de.raindancer.core.content.pack.ResourcePacks;
import de.raindancer.modules.minions.model.Job;
import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/** The minions' looks, one model per bone and job, shipped in the jar; {@code art/pack.py} writes them. */
public final class MinionsPack {

    public static final String NAMESPACE = "rainsminions";
    static final String ROOT = "/de/raindancer/modules/minions/pack/";
    private static final String OWNER = "Minions";
    private static final String NAME = "looks";

    private MinionsPack() {
    }

    public static List<String> files() {
        try (InputStream in = MinionsPack.class.getResourceAsStream(ROOT + "files.txt")) {
            if (in == null) {
                return List.of();
            }
            return new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)).lines()
                    .map(String::trim).filter(line -> !line.isEmpty()).toList();
        } catch (IOException unreadable) {
            return List.of();
        }
    }

    /** @throws IOException when the files could not be written out; minions then show as paper */
    public static void offer(Plugin plugin, ResourcePacks packs) throws IOException {
        JarPack.offer(plugin, packs, MinionsPack.class, ROOT, files(), OWNER, NAME, "Minions and their tools");
    }

    public static void withdraw(ResourcePacks packs) {
        packs.withdraw(OWNER.toLowerCase(Locale.ROOT) + ":" + NAME);
    }

    public static String boneModel(Job job, String bone) {
        return NAMESPACE + ":" + job.id() + "_" + bone;
    }

    public static String iconModel(Job job) {
        return NAMESPACE + ":" + job.id() + "_icon";
    }

    public static String badgeModel(Rarity tier) {
        return NAMESPACE + ":badge_" + tier.id();
    }

    /** Nothing: what the hand shows while it carries nothing. */
    public static String emptyModel() {
        return NAMESPACE + ":empty";
    }

    /** {@code working}, {@code hungry} for nothing to do, {@code full}. */
    public static String starModel(String state) {
        return NAMESPACE + ":star_" + state;
    }
}
