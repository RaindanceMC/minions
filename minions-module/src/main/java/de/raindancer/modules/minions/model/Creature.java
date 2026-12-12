package de.raindancer.modules.minions.model;

import de.raindancer.core.world.safety.Spot;
import org.bukkit.entity.EntityType;

import java.util.UUID;

/** An animal near a shepherd, as its rule sees it. */
public record Creature(UUID id, Spot at, EntityType type, boolean adult, boolean mayBreed, boolean shearable) {
}
