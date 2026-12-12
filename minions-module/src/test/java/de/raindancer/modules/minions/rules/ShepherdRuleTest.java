package de.raindancer.modules.minions.rules;

import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Creature;
import de.raindancer.modules.minions.model.Loose;
import de.raindancer.modules.minions.model.Work;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ShepherdRuleTest {

    private static final Spot HOME = new Spot("world", 0, 64, 0);
    private final ShepherdRule rule = new ShepherdRule();

    private static Creature sheep(int x, boolean woolly) {
        return new Creature(UUID.randomUUID(), HOME.offset(x, 0, 0), EntityType.SHEEP, true, true, woolly);
    }

    @Test
    @DisplayName("picks up eggs first, then shears, and leaves stones lying")
    void order() {
        Loose egg = new Loose(UUID.randomUUID(), HOME.offset(2, 0, 0), Material.EGG);
        Loose stone = new Loose(UUID.randomUUID(), HOME.offset(1, 0, 0), Material.COBBLESTONE);
        Creature woolly = sheep(1, true);
        assertThat(rule.next(HOME, 3, List.of(woolly), List.of(egg, stone), Set.of(), 16))
                .containsInstanceOf(Work.PickUp.class);
        assertThat(rule.next(HOME, 3, List.of(woolly), List.of(stone), Set.of(), 16))
                .containsInstanceOf(Work.Shear.class);
    }

    @Test
    @DisplayName("breeds two adults with their food, only below the cap and only with food in the chest")
    void breeds() {
        List<Creature> two = List.of(sheep(1, false), sheep(2, false));
        Work.Breed breed = (Work.Breed) rule.next(HOME, 3, two, List.of(), Set.of(Material.WHEAT), 16).orElseThrow();
        assertThat(breed.food()).isEqualTo(Material.WHEAT);
        assertThat(rule.next(HOME, 3, two, List.of(), Set.of(), 16)).as("no food").isEmpty();
        assertThat(rule.next(HOME, 3, two, List.of(), Set.of(Material.WHEAT), 2)).as("at the cap").isEmpty();
    }

    @Test
    @DisplayName("animals outside the radius are not its business")
    void radius() {
        assertThat(rule.next(HOME, 2, List.of(sheep(5, true)), List.of(), Set.of(), 16)).isEmpty();
    }
}
