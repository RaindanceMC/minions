package de.raindancer.modules.minions.rules;

import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Creature;
import de.raindancer.modules.minions.model.Loose;
import de.raindancer.modules.minions.model.Work;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** A shepherd's next piece of work: produce off the ground first, then wool, then a new animal. */
public final class ShepherdRule implements IMinionsRule {

    /** What each animal is bred with; the shepherd takes it from the chest beside it. */
    public static final Map<EntityType, Material> FOOD = Map.of(EntityType.SHEEP, Material.WHEAT,
            EntityType.COW, Material.WHEAT, EntityType.PIG, Material.CARROT, EntityType.CHICKEN, Material.WHEAT_SEEDS);

    public static boolean produce(Material type) {
        return type == Material.EGG || type == Material.FEATHER || type == Material.LEATHER
                || type.name().endsWith("_WOOL");
    }

    /**
     * @param foods what the chest beside it holds of {@link #FOOD}
     * @param cap   the most animals of one kind it breeds up to
     */
    public Optional<Work> next(Spot home, int radius, List<Creature> animals, List<Loose> items, Set<Material> foods,
                               int cap) {
        Comparator<Spot> nearest = Comparator.comparingLong(home::distanceSquaredTo);
        Optional<Loose> item = items.stream().filter(loose -> near(home, loose.at(), radius))
                .filter(loose -> produce(loose.type())).min(Comparator.comparing(Loose::at, nearest));
        if (item.isPresent()) {
            return Optional.of(new Work.PickUp(item.get().at(), item.get().id()));
        }
        List<Creature> close = animals.stream().filter(animal -> near(home, animal.at(), radius))
                .sorted(Comparator.comparing(Creature::at, nearest)).toList();
        for (Creature animal : close) {
            if (animal.type() == EntityType.SHEEP && animal.shearable()) {
                return Optional.of(new Work.Shear(animal.at(), animal.id()));
            }
        }
        for (Map.Entry<EntityType, Material> kind : FOOD.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            List<Creature> same = close.stream().filter(animal -> animal.type() == kind.getKey()).toList();
            List<Creature> ready = same.stream().filter(animal -> animal.adult() && animal.mayBreed()).toList();
            if (same.size() < cap && ready.size() >= 2 && foods.contains(kind.getValue())) {
                return Optional.of(new Work.Breed(ready.get(0).at(), ready.get(0).id(), ready.get(1).id(),
                        kind.getValue()));
            }
        }
        return Optional.empty();
    }

    private static boolean near(Spot home, Spot at, int radius) {
        return Math.abs(at.x() - home.x()) <= radius && Math.abs(at.z() - home.z()) <= radius
                && Math.abs(at.y() - home.y()) <= 2;
    }
}
