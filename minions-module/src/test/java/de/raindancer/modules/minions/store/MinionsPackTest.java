package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.MinionBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MinionsPackTest {

    private static String definition(String model) {
        return "assets/" + MinionsPack.NAMESPACE + "/items/" + model.substring(model.indexOf(':') + 1) + ".json";
    }

    @Test
    @DisplayName("every bone of every job, every star and every tier's badge has its item definition in the jar")
    void everyLookShips() {
        List<String> wanted = new ArrayList<>();
        for (Job job : Job.values()) {
            for (String bone : MinionBody.BONES) {
                wanted.add(definition(MinionsPack.boneModel(job, bone)));
            }
            wanted.add(definition(MinionsPack.iconModel(job)));
        }
        for (Rarity tier : Rarity.values()) {
            wanted.add(definition(MinionsPack.badgeModel(tier)));
        }
        for (String star : List.of("working", "hungry", "full")) {
            wanted.add(definition(MinionsPack.starModel(star)));
        }
        wanted.add(definition(MinionsPack.emptyModel()));
        assertThat(MinionsPack.files()).containsAll(wanted);
        for (String file : MinionsPack.files()) {
            try (InputStream in = MinionsPack.class.getResourceAsStream(MinionsPack.ROOT + file)) {
                assertThat(in).as(file + " is listed but not in the jar").isNotNull();
            } catch (java.io.IOException unreadable) {
                throw new AssertionError(file, unreadable);
            }
        }
    }

    @Test
    @DisplayName("every model names a particle texture or a parent, or the client logs a missing texture")
    void everyModelHasAParticle() throws java.io.IOException {
        for (String file : MinionsPack.files()) {
            if (!file.contains("/models/")) {
                continue;
            }
            try (InputStream in = MinionsPack.class.getResourceAsStream(MinionsPack.ROOT + file)) {
                String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertThat(json).as(file).containsAnyOf("\"particle\"", "\"parent\"");
            }
        }
    }

    @Test
    @DisplayName("the figure's skeleton is the one the art was cut for")
    void skeleton() {
        assertThat(MinionBody.model(Job.FARMER, Rarity.EPIC, "working").bones())
                .extracting(bone -> bone.name())
                .containsExactly("body", "leg_r", "leg_l", "arm_r", "arm_l", "head", "star", "held", "badge");
    }
}
