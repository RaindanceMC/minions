package de.raindancer.modules.minions.model;

import de.raindancer.core.world.safety.Spot;
import org.bukkit.Material;

import java.util.UUID;

/** An item lying on the ground near a shepherd. */
public record Loose(UUID id, Spot at, Material type) {
}
