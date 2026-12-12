package de.raindancer.modules.minions.screen;

import de.raindancer.core.ui.menu.Icons;
import de.raindancer.core.ui.menu.Menu;
import de.raindancer.core.ui.menu.MenuLayout;
import de.raindancer.modules.minions.MinionsServices;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.service.TendService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.List;

/** {@code /minions}: every minion you have, where it stands and what it holds, and buying more. */
public final class MinionsMenu extends Menu implements IMinionsScreen {

    private static final MiniMessage MINI = MiniMessage.miniMessage();
    private static final int[] BANDS = {MenuLayout.WHO, MenuLayout.RULES, MenuLayout.LAND};

    private final MinionsServices services;

    public MinionsMenu(MinionsServices services, Player viewer) {
        super(viewer, services.brand(), null);
        this.services = services;
    }

    @Override
    protected Component title() {
        return MINI.deserialize("<dark_gray>Your minions");
    }

    @Override
    public String breadcrumb() {
        return "Minions";
    }

    @Override
    protected void render() {
        TendService tend = services.tend();
        List<Minion> mine = tend.of(viewer);
        set(MenuLayout.HEADER_SUBJECT, Icons.of(Material.WHEAT, "<yellow>Your minions", List.of(
                "<gray>Placed <white>" + mine.size() + "</white> of <white>" + tend.slots(viewer) + "</white> slots",
                "<gray>Right click the top of a block with one to place it.",
                "<gray>Right click a placed one to open it.")));
        for (int n = 0; n < Math.min(mine.size(), BANDS.length * 7); n++) {
            Minion minion = mine.get(n);
            band(BANDS[n / 7], n % 7 + 1, Icons.showing(tend.items().item(minion.kind()),
                    TendService.title(minion.kind()), List.of(
                            "<gray>At <white>" + minion.spot().x() + ", " + minion.spot().y() + ", "
                                    + minion.spot().z() + "</white> in " + minion.spot().world(),
                            "<gray>Holds <white>" + minion.storedCount() + "</white> of "
                                    + minion.stats().capacity(),
                            "<yellow>Click to open")),
                    click -> new MinionMenu(services, viewer, minion.id(), this).open());
        }
        toolbar(2, Icons.of(Material.EMERALD, "<green>Buy a minion",
                "<gray>A common minion of any job, for Drachma."), click -> new ShopMenu(services, viewer, this).open());
        String price = TendService.money(tend.slotPrice(viewer));
        toolbar(6, tend.mayBuySlot(viewer), Icons.of(Material.GOLD_INGOT, "<gold>Buy a slot",
                "<gray>Room for one more minion.", "<gold>Costs " + price),
                "You have every slot there is", click -> new ConfirmScreen(services, viewer, this,
                        "Buy a minion slot for " + price + "?", List.of("You can place one more minion."),
                        () -> tend.buySlot(viewer)).open());
    }

    @Override
    protected List<String> helpLines() {
        return List.of(
                "Minions farm real farms: crops, melons and cane, trees, animals.",
                "Buy them and their upgrades with Drachma, never with real money.",
                "A minion only works while its chunk is loaded, and makes up a few hours after.");
    }

    @Override
    public String describe() {
        return "every minion the viewer has, and buying minions and slots";
    }
}
