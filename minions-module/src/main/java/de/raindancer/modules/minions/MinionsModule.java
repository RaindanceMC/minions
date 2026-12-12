package de.raindancer.modules.minions;

import de.raindancer.core.content.items.ItemGiver;
import de.raindancer.core.content.items.ItemGivers;
import de.raindancer.core.content.pack.ResourcePacks;
import de.raindancer.core.data.settings.SettingsStore;
import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.ui.messages.Messages;
import de.raindancer.modules.api.FlexModule;
import de.raindancer.modules.api.ModuleCommand;
import de.raindancer.modules.api.ModuleContext;
import de.raindancer.modules.api.ModuleInfo;
import de.raindancer.modules.minions.listener.ChunkListener;
import de.raindancer.modules.minions.listener.MinionClickListener;
import de.raindancer.modules.minions.listener.PlaceListener;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.screen.MinionMenu;
import de.raindancer.modules.minions.service.BodyService;
import de.raindancer.modules.minions.service.MinionItems;
import de.raindancer.modules.minions.service.MinionService;
import de.raindancer.modules.minions.service.TripService;
import de.raindancer.modules.minions.service.TendService;
import de.raindancer.modules.minions.service.WorkService;
import de.raindancer.modules.minions.store.MinionStore;
import de.raindancer.modules.minions.store.MinionsPack;
import de.raindancer.modules.minions.util.PermissionNodes;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.World;

import java.io.IOException;
import java.util.List;

/**
 * Small helpers that farm real farms: they harvest and replant crops, cut melons and cane, fell trees and tend
 * animals around where they stand, bought and upgraded with Drachma along Core's rarity ladder.
 */
public final class MinionsModule implements FlexModule {

    private static final ModuleInfo INFO = ModuleInfo.of("minions", "Minions", "0.2.0")
            .describedAs("Minions that farm real farms: crops, melons and cane, trees and animals")
            .by("Raindancer118");

    /** How often changed minions are written out, in seconds. */
    private static final int SAVE_SECONDS = 30;

    private MinionService minions;
    private BodyService bodies;
    private ResourcePacks packs;

    @Override
    public ModuleInfo info() {
        return INFO;
    }

    @Override
    public void enable(ModuleContext context) {
        LogChannel log = context.log();
        SettingsStore<MinionsSettings> settings = context.settings(MinionsSettings.class, MinionsSettings.DEFAULTS);
        Messages messages = context.core().messages();
        messages.defineFrom(MinionsModule.class.getResourceAsStream("messages.yml"),
                context.chat().brand()::chatPrefix);
        int registered = PermissionNodes.register(context.plugin().getServer());
        if (registered > 0) {
            log.info("{} permission(s) registered.", registered);
        }

        PlacementRule placement = new PlacementRule();
        minions = new MinionService(new MinionStore(context.dataFolder()), placement, log, settings.current());
        minions.load(System.currentTimeMillis());
        bodies = new BodyService(context.plugin());
        WorkService work = new WorkService(context.plugin(), minions, bodies, new TripService(context.plugin(), bodies),
                context.core().land(), placement, settings.current());
        MinionItems items = new MinionItems(context.core().items(), context.core().itemFactory());
        int defined = items.defineAll();
        if (defined > 0) {
            log.info("{} minion item(s) defined.", defined);
        }
        ItemGiver giver = items.giver();
        ItemGivers.provide(context.plugin(), MinionItems.PLUGIN, giver);
        context.closeWith(() -> ItemGivers.retract(giver));
        TendService tend = new TendService(context.plugin(), minions, bodies, work, items, messages,
                context.core().land(), placement);
        settings.onChange(value -> {
            minions.settings(value);
            work.settings(value);
            bodies.settings(value);
            items.settings(value);
            tend.settings(value);
        });

        packs = context.core().resourcePacks();
        try {
            MinionsPack.offer(context.plugin(), packs);
        } catch (IOException unwritable) {
            log.warn("The minion looks could not be written out ({}); minions show as paper.",
                    unwritable.getMessage());
        }

        MinionsServices services = new MinionsServices(messages, context.chat().brand(), tend);
        context.listener(new PlaceListener(tend, placement, messages));
        context.listener(new MinionClickListener(tend, bodies, placement, messages,
                (player, id) -> new MinionMenu(services, player, id, null).open()));
        context.listener(new ChunkListener(minions, bodies));

        for (Minion minion : minions.all()) {
            World world = context.plugin().getServer().getWorld(minion.spot().world());
            if (world != null && world.isChunkLoaded(minion.spot().x() >> 4, minion.spot().z() >> 4)) {
                Scheduling.region(context.plugin(), BodyService.location(world, minion.spot(), 0), () -> {
                    if (!bodies.shown(minion.id())) {
                        bodies.show(minion, world);
                    }
                });
            }
        }
        ScheduledTask clock = Scheduling.globalTimer(context.plugin(), 40L, 20L,
                task -> work.tick(System.currentTimeMillis()));
        context.closeWith(clock::cancel);
        ScheduledTask saver = Scheduling.asyncTimer(context.plugin(), SAVE_SECONDS, SAVE_SECONDS,
                task -> minions.saveIfChanged());
        context.closeWith(saver::cancel);

        MinionsCommands.ready(services);
        log.info("Minions is up: {} placed.", minions.all().size());
    }

    @Override
    public List<ModuleCommand> commands() {
        return MinionsCommands.declared();
    }

    @Override
    public void disable() {
        MinionsCommands.stopped();
        if (bodies != null) {
            bodies.hideAll();
        }
        if (minions != null) {
            minions.saveStopped(System.currentTimeMillis());
        }
        if (packs != null) {
            MinionsPack.withdraw(packs);
        }
    }
}
