package de.raindancer.modules.minions.service;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.content.items.CustomItem;
import de.raindancer.core.content.items.CustomItems;
import de.raindancer.core.content.items.ItemFactory;
import de.raindancer.core.content.items.ItemGiver;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.MinionKind;
import de.raindancer.modules.minions.model.TierStats;
import de.raindancer.modules.minions.store.MinionsPack;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A minion as an item, {@code minions:farmer-epic}: what a player buys, places and picks up again. Core's
 * {@code /give} hands every job at every tier out through {@link #giver()}.
 */
public final class MinionItems implements IMinionsService {

    public static final String PLUGIN = "minions";

    private final CustomItems items;
    private final ItemFactory factory;

    public MinionItems(CustomItems items, ItemFactory factory) {
        this.items = items;
        this.factory = factory;
    }

    @Override
    public void settings(MinionsSettings settings) {
        // What a minion item is does not change with the settings.
    }

    /** @return how many were new */
    public int defineAll() {
        int added = 0;
        for (MinionKind kind : kinds()) {
            added += items.defineIfAbsent(definition(kind)) ? 1 : 0;
        }
        return added;
    }

    public static List<MinionKind> kinds() {
        List<MinionKind> all = new ArrayList<>();
        for (Job job : Job.values()) {
            for (Rarity tier : Rarity.values()) {
                all.add(new MinionKind(job, tier));
            }
        }
        return all;
    }

    static CustomItem definition(MinionKind kind) {
        TierStats stats = TierStats.of(kind.tier());
        return CustomItem.builder(PLUGIN, kind.id())
                .material(Material.PAPER)
                .name(kind.tier().tag() + kind.tier().title() + " " + kind.job().title() + " Minion")
                .lore(lore(kind.job(), stats))
                .itemModel(MinionsPack.iconModel(kind.job()))
                .glowing(kind.tier().atLeast(Rarity.LEGENDARY))
                .notAnIngredient()
                .build();
    }

    static List<String> lore(Job job, TierStats stats) {
        return List.of("<gray>" + job.summary(),
                "<dark_gray>Works every <white>" + stats.intervalSeconds() + " s</white>, "
                        + (stats.radius() * 2 + 1) + "×" + (stats.radius() * 2 + 1) + " blocks around it",
                "<dark_gray>Holds <white>" + stats.storageStacks() + " stacks</white>, makes up "
                        + stats.catchUpHours() + " h while nobody is near",
                "<yellow>Right click the top of a block to place it.");
    }

    public ItemStack item(MinionKind kind) {
        CustomItem definition = items.byKey(PLUGIN + ":" + kind.id()).orElseGet(() -> definition(kind));
        return factory.create(definition, 1).orElseGet(() -> new ItemStack(Material.PAPER));
    }

    public Optional<MinionKind> kindOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir()) {
            return Optional.empty();
        }
        return factory.keyOf(stack).filter(key -> key.startsWith(PLUGIN + ":"))
                .flatMap(key -> MinionKind.parse(key.substring(PLUGIN.length() + 1)));
    }

    public ItemGiver giver() {
        return new ItemGiver() {
            @Override
            public Optional<ItemStack> make(String id, int amount) {
                return MinionKind.parse(id).map(kind -> {
                    ItemStack stack = item(kind);
                    stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
                    return stack;
                });
            }

            @Override
            public List<String> ids() {
                return kinds().stream().map(MinionKind::id).toList();
            }
        };
    }
}
