package de.raindancer.modules.minions.listener;

import org.bukkit.event.Listener;

import java.util.UUID;

/** A listener that remembers somebody lets go of them when they leave. */
public interface IMinionsListener extends Listener {

    default void forget(UUID player) {
    }
}
