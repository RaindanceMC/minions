package de.raindancer.modules.minions.screen;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.ui.menu.Icons;
import de.raindancer.core.ui.menu.Menu;
import de.raindancer.core.ui.menu.MenuLayout;
import de.raindancer.modules.minions.MinionsServices;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.MinionKind;
import de.raindancer.modules.minions.model.TierStats;
import de.raindancer.modules.minions.service.TendService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/** A common minion of each job, for Drachma. Higher tiers are reached by upgrading, never bought outright. */
public final class ShopMenu extends Menu implements IMinionsScreen {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final MinionsServices services;

    public ShopMenu(MinionsServices services, Player viewer, Menu parent) {
        super(viewer, services.brand(), parent);
        this.services = services;
    }

    @Override
    protected Component title() {
        return MINI.deserialize("<dark_gray>Buy a minion");
    }

    @Override
    public String breadcrumb() {
        return "Buy";
    }

    @Override
    protected void render() {
        TendService tend = services.tend();
        String price = TendService.money(TierStats.of(Rarity.COMMON).price());
        int column = 1;
        for (Job job : Job.values()) {
            MinionKind kind = new MinionKind(job, Rarity.COMMON);
            List<String> lore = new ArrayList<>(List.of("<gray>" + job.summary(), "<gold>Costs " + price));
            band(MenuLayout.RULES, column, Icons.showing(tend.items().item(kind), TendService.title(kind), lore),
                    click -> new ConfirmScreen(services, viewer, this, "Buy it for " + price + "?",
                            List.of("A common " + job.title().toLowerCase(java.util.Locale.ROOT)
                                    + " minion goes into your inventory."), () -> tend.buy(viewer, job)).open());
            column += 2;
        }
    }

    @Override
    protected List<String> helpLines() {
        return List.of(
                "Every minion starts common.",
                "Upgrade it on its own page: faster, wider, more room.",
                "Placing one needs a free slot; buy more on the minions page.");
    }

    @Override
    public String describe() {
        return "buying a common minion of each job";
    }
}
