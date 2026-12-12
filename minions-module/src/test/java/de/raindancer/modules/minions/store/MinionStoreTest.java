package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.core.world.safety.Spot;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.Minion;
import org.bukkit.Material;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MinionStoreTest {

    @TempDir
    Path folder;

    @Test
    @DisplayName("minions and bought slots come back exactly as they were written")
    void roundTrip() {
        UUID owner = UUID.randomUUID();
        Minion minion = new Minion(UUID.randomUUID(), owner, Job.LUMBERJACK, Rarity.LEGENDARY,
                new Spot("world", 10, 64, -3), 90f, Map.of(Material.OAK_LOG, 40, Material.OAK_SAPLING, 3), 1234L);
        MinionStore store = new MinionStore(folder);
        assertThat(store.write(new MinionStore.Contents(List.of(minion), Map.of(owner, 2), 0))).isTrue();

        MinionStore.Contents read = new MinionStore(folder).read(problem -> {
            throw new AssertionError(problem);
        });
        assertThat(read.minions()).containsExactly(minion);
        assertThat(read.boughtSlots()).containsEntry(owner, 2);
        assertThat(read.stoppedAt()).isZero();
    }

    @Test
    @DisplayName("a clean stop is remembered, so the downtime is not made up for as growing time")
    void stoppedAt() {
        MinionStore store = new MinionStore(folder);
        store.write(new MinionStore.Contents(List.of(), Map.of(), 5_000L));
        assertThat(store.read(problem -> { }).stoppedAt()).isEqualTo(5_000L);
        store.write(new MinionStore.Contents(List.of(), Map.of(), 0));
        assertThat(store.read(problem -> { }).stoppedAt()).as("running again: no stop to remember").isZero();
    }

    @Test
    @DisplayName("a broken entry is reported and left out; the rest still loads")
    void brokenEntry() throws Exception {
        Files.writeString(folder.resolve("minions.yml"), """
                minions:
                  not-a-uuid:
                    job: farmer
                  %s:
                    owner: %s
                    job: wizard
                    tier: rare
                """.formatted(UUID.randomUUID(), UUID.randomUUID()));
        List<String> problems = new ArrayList<>();
        assertThat(new MinionStore(folder).read(problems::add).minions()).isEmpty();
        assertThat(problems).hasSize(2);
    }
}
