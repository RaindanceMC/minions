package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.content.pack.JarPack;
import de.raindancer.core.content.pack.ResourcePacks;
import de.raindancer.core.platform.client.Bedrock;
import de.raindancer.modules.minions.model.Job;
import org.bukkit.plugin.Plugin;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The minions' looks, one model per bone and job, shipped in the jar; {@code art/pack.py} writes them. */
public final class MinionsPack {

    public static final String NAMESPACE = "rainsminions";
    static final String ROOT = "/de/raindancer/modules/minions/pack/";
    static final String BEDROCK_ROOT = "/de/raindancer/modules/minions/bedrock/";
    /** Geyser's mapping from each look (a paper with that item model) to its Bedrock wearable. */
    public static final String MAPPING = "rainsminions.json";
    private static volatile Set<String> bedrockLooks;
    private static final String OWNER = "Minions";
    private static final String NAME = "looks";

    private MinionsPack() {
    }

    public static List<String> files() {
        return lines(ROOT + "files.txt");
    }

    /** The files of the Bedrock pack, by their path in it. */
    public static List<String> bedrockFiles() {
        return lines(BEDROCK_ROOT + "files.txt");
    }

    /** The looks the Bedrock pack has a wearable for: what a figure's stand-ins may wear. */
    public static Set<String> bedrockLooks() {
        Set<String> looks = bedrockLooks;
        if (looks == null) {
            looks = Set.copyOf(lines(BEDROCK_ROOT + "looks.txt"));
            bedrockLooks = looks;
        }
        return looks;
    }

    /**
     * Writes {@code rainsminions.mcpack} and {@code rainsminions.json} into {@code folder}: they go into Geyser's
     * {@code packs/} and {@code custom_mappings/}.
     */
    public static Path writeBedrock(Path folder) throws IOException {
        Path pack = Bedrock.writePack(folder.resolve(NAMESPACE + ".mcpack"),
                Bedrock.resources(MinionsPack.class, BEDROCK_ROOT, bedrockFiles()));
        try (InputStream in = MinionsPack.class.getResourceAsStream(BEDROCK_ROOT + MAPPING)) {
            if (in == null) {
                throw new IOException("The jar has no " + MAPPING);
            }
            Files.write(folder.resolve(MAPPING), in.readAllBytes());
        }
        return pack;
    }

    private static List<String> lines(String resource) {
        try (InputStream in = MinionsPack.class.getResourceAsStream(resource)) {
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
