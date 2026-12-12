package de.raindancer.modules.minions.service;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.platform.log.Log;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.MinionsSettings;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Minion;
import de.raindancer.modules.minions.rules.PlacementRule;
import de.raindancer.modules.minions.store.MinionStore;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MinionServiceTest {

    @TempDir
    Path folder;

    private static Minion minion(int x) {
        return new Minion(UUID.randomUUID(), UUID.randomUUID(), Job.FARMER, Rarity.COMMON, new Spot("world", x, 64, 0),
                0f, Map.of(), 1_000L);
    }

    @Test
    @DisplayName("an edit made by hand (/documents import) is read again: changed minions take it, gone ones go, new ones come")
    void rereadsAnEdit() {
        MinionService service = new MinionService(new MinionStore(folder), new PlacementRule(), Log.of("test"),
                MinionsSettings.DEFAULTS);
        Minion kept = minion(0);
        Minion dropped = minion(16);
        service.add(kept);
        service.add(dropped);
        service.saveIfChanged();

        Minion filled = kept.withStored(Map.of(Material.WHEAT, 100));
        Minion moved = minion(32);
        Minion added = minion(48);
        Minion movedBefore = new Minion(moved.id(), moved.owner(), moved.job(), moved.tier(), new Spot("world", 5, 64, 5),
                0f, Map.of(), 1_000L);
        service.add(movedBefore);
        service.saveIfChanged();
        new MinionStore(folder).write(new MinionStore.Contents(List.of(filled, moved, added), Map.of(), 0));

        MinionService.Reread reread = service.reread();

        assertThat(service.get(kept.id())).contains(filled);
        assertThat(service.get(dropped.id())).isEmpty();
        assertThat(reread.gone()).containsExactly(dropped.id());
        assertThat(reread.moved()).containsExactly(moved.id());
        assertThat(reread.added()).containsExactly(added.id());
        assertThat(service.inChunk("world", 0, 0)).extracting(Minion::id).contains(kept.id()).doesNotContain(moved.id());
        assertThat(service.inChunk("world", 2, 0)).extracting(Minion::id).contains(moved.id());
    }
}
