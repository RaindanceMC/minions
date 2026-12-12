package de.raindancer.modules.minions.screen;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.ui.menu.Icons;
import de.raindancer.core.ui.menu.Menu;
import de.raindancer.core.ui.menu.MenuLayout;
import de.raindancer.modules.minions.MinionsServices;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.model.TierStats;
import de.raindancer.modules.minions.service.TendService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** One minion: what it holds, collecting it, upgrading it a tier, picking it up. */
public final class MinionMenu extends Menu implements IMinionsScreen {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final int SHOWN_KINDS = 7;

    private final MinionsServices services;
    private final UUID id;

    public MinionMenu(MinionsServices services, Player viewer, UUID id, Menu parent) {
        super(viewer, services.brand(), parent);
        this.services = services;
        this.id = id;
    }

    private Optional<Minion> minion() {
        return services.tend().minions().get(id);
    }

    @Override
    protected Component title() {
        return MINI.deserialize("<dark_gray>" + minion().map(m -> m.job().title() + " Minion").orElse("Minion"));
    }

    @Override
    public String breadcrumb() {
        return minion().map(m -> m.job().title() + " Minion").orElse("Minion");
    }

    @Override
    protected void render() {
        Optional<Minion> found = minion();
        if (found.isEmpty()) {
            set(MenuLayout.HEADER_SUBJECT, Icons.of(Material.BARRIER, "<gray>This minion is gone",
                    "<dark_gray>Picked up, or taken away by staff."));
            return;
        }
        Minion minion = found.get();
        TendService tend = services.tend();
        TierStats stats = minion.stats();
        set(MenuLayout.HEADER_SUBJECT, Icons.showing(tend.items().item(minion.kind()), TendService.title(minion.kind()),
                List.of("<gray>" + minion.job().summary(),
                        "<gray>Holds <white>" + minion.storedCount() + "</white> of <white>" + stats.capacity(),
                        "<gray>Stands at <white>" + minion.spot().x() + ", " + minion.spot().y() + ", "
                                + minion.spot().z() + "</white> in " + minion.spot().world(),
                        "<dark_gray>A chest or barrel beside it is filled first.")));

        boolean near = tend.near(viewer, minion);
        band(MenuLayout.RULES, 2, near && minion.storedCount() > 0, Icons.of(Material.CHEST, "<green>Collect",
                "<gray>Takes what it holds into your inventory.",
                "<dark_gray>What does not fit stays in the minion."),
                near ? "It holds nothing yet" : "Stand next to it to collect", click -> {
                    tend.collect(viewer, id);
                    refresh();
                });

        Optional<Rarity> next = tend.nextTier(minion);
        if (next.isPresent()) {
            TierStats better = TierStats.of(next.get());
            String price = TendService.money(better.price());
            band(MenuLayout.RULES, 4, Icons.of(Material.EXPERIENCE_BOTTLE,
                    "<yellow>Upgrade to " + next.get().tag() + next.get().title(), List.of(
                            "<gray>Works every <white>" + better.intervalSeconds() + " s</white> (now "
                                    + stats.intervalSeconds() + " s)",
                            "<gray>Reaches <white>" + better.radius() + "</white> blocks (now " + stats.radius() + ")",
                            "<gray>Holds <white>" + better.storageStacks() + " stacks</white> (now "
                                    + stats.storageStacks() + ")",
                            "<gray>Makes up <white>" + better.catchUpHours() + " h</white> asleep (now "
                                    + stats.catchUpHours() + " h)",
                            "<gold>Costs " + price)), click -> new ConfirmScreen(services, viewer, this,
                    "Upgrade for " + price + "?", List.of("Your minion becomes "
                            + next.get().title().toLowerCase(java.util.Locale.ROOT) + ".",
                            "What it holds stays in it."), () -> tend.upgrade(viewer, id)).open());
        } else {
            band(MenuLayout.RULES, 4, Icons.of(Material.NETHER_STAR, "<aqua>Highest tier",
                    "<gray>A mythic minion cannot climb further."));
        }

        band(MenuLayout.RULES, 6, near, Icons.of(Material.HOPPER, "<yellow>Pick up",
                "<gray>Back into your inventory as an item, tier and all.",
                "<dark_gray>It hands you what it holds first."), "Stand next to it to pick it up", click -> {
                    tend.pickUp(viewer, id);
                    if (minion().isEmpty()) {
                        viewer.closeInventory();
                    } else {
                        refresh();
                    }
                });

        List<Map.Entry<Material, Integer>> held = new ArrayList<>(minion.stored().entrySet());
        held.sort(Map.Entry.<Material, Integer>comparingByValue().reversed());
        for (int n = 0; n < Math.min(SHOWN_KINDS, held.size()); n++) {
            Map.Entry<Material, Integer> entry = held.get(n);
            band(MenuLayout.LAND, n + 1, Icons.of(entry.getKey(), "<white>" + name(entry.getKey()),
                    "<gray>" + entry.getValue() + " held"));
        }
    }

    private static String name(Material material) {
        String words = material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    @Override
    protected List<String> helpLines() {
        return List.of(
                "A minion works the blocks or animals around it.",
                "It stops when it is full; collect it now and then.",
                "Asleep, it makes up for a few hours when you come back.");
    }

    @Override
    public String describe() {
        return "one minion: collecting, upgrading and picking it up";
    }
}
