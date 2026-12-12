package de.raindancer.modules.minions;

import de.raindancer.core.data.settings.Describe;
import de.raindancer.core.data.settings.In;
import de.raindancer.core.data.settings.Key;
import de.raindancer.core.data.settings.Settings;
import de.raindancer.core.data.settings.Title;
import de.raindancer.core.data.settings.Topic;
import org.bukkit.Material;

/** How many minions somebody may have, what more cost, and how far shepherds breed. */
@Settings(id = "minions", topics = {
        @Topic(path = "minions", title = "Minions", icon = Material.WHEAT),
})
public record MinionsSettings(

        @In("minions") @Title("Minions at work")
        @Describe("Off, every minion stands still: no work, no catching up. Handy while something is looked into.")
        @Key("working")
        boolean working,

        @In("minions") @Title("Slots everybody has")
        @Describe("How many minions every player may place without buying more.")
        @Key("slots")
        int slots,

        @In("minions") @Title("Most slots")
        @Describe("The most minions one player may ever place, bought slots included.")
        @Key("most-slots")
        int mostSlots,

        @In("minions") @Title("Price of a slot")
        @Describe("Drachma for the first bought slot. Each further one costs this once more: 5000, 10000, 15000.")
        @Key("slot-price")
        long slotPrice,

        @In("minions") @Title("Animals a shepherd breeds up to")
        @Describe("A shepherd stops breeding a kind of animal once this many of it are around it.")
        @Key("animal-cap")
        int animalCap,

        @In("minions") @Title("Minions for Bedrock players")
        @Describe("Bedrock players see each minion as small armor stands wearing its looks, which only they get sent. "
                + "Needs the minions' Bedrock pack and mapping in Geyser (plugins/RainsMinions/bedrock). Applies to "
                + "minions shown from then on, the rest after a restart.")
        @Key("bedrock")
        boolean bedrock) {

    public MinionsSettings {
        slots = Math.max(0, slots);
        mostSlots = Math.max(slots, mostSlots);
        slotPrice = Math.max(0, slotPrice);
        animalCap = Math.max(2, animalCap);
    }

    public static final MinionsSettings DEFAULTS = new MinionsSettings(true, 3, 10, 5_000, 16, true);
}
