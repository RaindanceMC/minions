package de.raindancer.modules.minions;

import de.raindancer.core.ui.chat.Brand;
import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.minions.service.TendService;

/** What the command and the screens need, built once by the module. */
public record MinionsServices(Messages messages, Brand brand, TendService tend) {
}
