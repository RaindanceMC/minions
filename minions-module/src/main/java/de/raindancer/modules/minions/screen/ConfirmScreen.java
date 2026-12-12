package de.raindancer.modules.minions.screen;

import de.raindancer.core.ui.menu.ConfirmMenu;
import de.raindancer.core.ui.menu.Menu;
import de.raindancer.modules.minions.MinionsServices;
import org.bukkit.entity.Player;

import java.util.List;

/** Core's confirmation, before anything is paid for. */
public final class ConfirmScreen extends ConfirmMenu implements IMinionsScreen {

    public ConfirmScreen(MinionsServices services, Player viewer, Menu parent, String question,
                         List<String> consequences, Runnable onYes) {
        super(viewer, services.brand(), parent, question, consequences, onYes);
    }

    @Override
    public String describe() {
        return "asking before Drachma is paid";
    }
}
