package de.raindancer.modules.minions.model;

import org.bukkit.Material;

import java.util.Locale;
import java.util.Optional;

/** What a minion works: which plants or animals around it, and what its look is called in the pack. */
public enum Job {
    FARMER("Farmer", Material.WHEAT,
            "Harvests grown wheat, carrots, potatoes, beetroot and nether wart, and plants them again."),
    HARVESTER("Harvester", Material.MELON_SLICE,
            "Cuts melons and pumpkins off their stems, and sugar cane, bamboo and cactus above the bottom piece."),
    LUMBERJACK("Lumberjack", Material.OAK_LOG,
            "Fells grown trees and plants a sapling where each one stood."),
    SHEPHERD("Shepherd", Material.SHEARS,
            "Shears sheep, picks up eggs and feathers, and breeds animals with food from the chest beside it.");

    private final String title;
    private final Material icon;
    private final String summary;

    Job(String title, Material icon, String summary) {
        this.title = title;
        this.icon = icon;
        this.summary = summary;
    }

    public String title() {
        return title;
    }

    public Material icon() {
        return icon;
    }

    public String summary() {
        return summary;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Job> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String wanted = text.trim().toLowerCase(Locale.ROOT);
        for (Job job : values()) {
            if (job.id().equals(wanted)) {
                return Optional.of(job);
            }
        }
        return Optional.empty();
    }
}
