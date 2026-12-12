package de.raindancer.modules.minions.store;

import de.raindancer.core.content.Rarity;
import de.raindancer.modules.minions.model.Job;
import de.raindancer.modules.minions.model.MinionBody;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;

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

    private static JsonObject bedrockJson(String file) {
        try (InputStream in = MinionsPack.class.getResourceAsStream(MinionsPack.BEDROCK_ROOT + file)) {
            assertThat(in).as(file + " in the Bedrock pack").isNotNull();
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException unreadable) {
            throw new AssertionError(file, unreadable);
        }
    }

    private static String path(String look) {
        return look.substring(look.indexOf(':') + 1);
    }

    @Test
    @DisplayName("on Bedrock every look a minion wears has a mapping, an attachable, its geometry and its texture")
    void everyLookShipsForBedrock() {
        Set<String> wanted = new HashSet<>();
        for (Job job : Job.values()) {
            MinionBody.BONES.forEach(bone -> wanted.add(MinionsPack.boneModel(job, bone)));
        }
        for (Rarity tier : Rarity.values()) {
            wanted.add(MinionsPack.badgeModel(tier));
        }
        for (String star : List.of("working", "hungry", "full")) {
            wanted.add(MinionsPack.starModel(star));
        }
        assertThat(MinionsPack.bedrockLooks()).containsExactlyInAnyOrderElementsOf(wanted);

        Set<String> files = Set.copyOf(MinionsPack.bedrockFiles());
        assertThat(files).contains("manifest.json", "pack_icon.png", "textures/item_texture.json");
        JsonArray mapped = bedrockJson(MinionsPack.MAPPING).getAsJsonObject("items").getAsJsonArray("minecraft:paper");
        Set<String> mappedLooks = new HashSet<>();
        for (JsonElement element : mapped) {
            JsonObject definition = element.getAsJsonObject();
            String look = definition.get("model").getAsString();
            mappedLooks.add(look);
            assertThat(definition.get("bedrock_identifier").getAsString()).isEqualTo(look);
            assertThat(definition.getAsJsonObject("components").getAsJsonObject("minecraft:equippable")
                    .get("slot").getAsString()).as(look).isEqualTo("head");
        }
        assertThat(mappedLooks).containsExactlyInAnyOrderElementsOf(wanted);

        for (String look : wanted) {
            String attachable = "attachables/" + MinionsPack.NAMESPACE + "/" + path(look) + ".json";
            String geometry = "models/entity/" + MinionsPack.NAMESPACE + "/" + path(look) + ".geo.json";
            assertThat(files).contains(attachable, geometry);
            JsonObject description = bedrockJson(attachable).getAsJsonObject("minecraft:attachable")
                    .getAsJsonObject("description");
            assertThat(description.get("identifier").getAsString()).isEqualTo(look);
            String texture = description.getAsJsonObject("textures").get("default").getAsString();
            assertThat(files).as(look + "'s texture").contains(texture + ".png");
            JsonObject geo = bedrockJson(geometry).getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
            assertThat(geo.getAsJsonObject("description").get("identifier").getAsString())
                    .isEqualTo(description.getAsJsonObject("geometry").get("default").getAsString());
            JsonObject bone = geo.getAsJsonArray("bones").get(0).getAsJsonObject();
            assertThat(bone.get("name").getAsString()).as("bound to the stand's head").isEqualTo("head");
            assertThat(bone.getAsJsonArray("cubes")).as(look + " has something to show").isNotEmpty();
        }
        for (String file : files) {
            try (InputStream in = MinionsPack.class.getResourceAsStream(MinionsPack.BEDROCK_ROOT + file)) {
                assertThat(in).as(file + " is listed but not in the jar").isNotNull();
            } catch (java.io.IOException unreadable) {
                throw new AssertionError(file, unreadable);
            }
        }
    }

    @Test
    @DisplayName("a Bedrock head sits on the stand's neck at the figure's size, its face to the front (north)")
    void bedrockHeadFacesForward() {
        JsonObject head = bedrockJson("models/entity/rainsminions/farmer_head.geo.json")
                .getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject().getAsJsonArray("bones").get(0)
                .getAsJsonObject().getAsJsonArray("cubes").get(0).getAsJsonObject();
        float units = 8 * MinionBody.SCALE * 2; // 8 design pixels, 1/32 block a unit on a small stand
        assertThat(head.getAsJsonArray("size").get(1).getAsFloat()).isCloseTo(units, org.assertj.core.api.Assertions.within(1e-3f));
        assertThat(head.getAsJsonArray("origin").get(1).getAsFloat()).as("on the neck").isEqualTo(24f);
        JsonArray front = head.getAsJsonObject("uv").getAsJsonObject("north").getAsJsonArray("uv");
        assertThat(front.get(0).getAsFloat()).as("the painted face is at the atlas' corner").isLessThan(1f);
        assertThat(front.get(1).getAsFloat()).isLessThan(1f);
    }

    @Test
    @DisplayName("written out, the Bedrock pack holds every file and the Geyser mapping lies beside it")
    void writesBedrock(@TempDir Path folder) throws Exception {
        Path pack = MinionsPack.writeBedrock(folder);
        try (ZipFile zip = new ZipFile(pack.toFile())) {
            assertThat(zip.stream().map(entry -> entry.getName()).toList())
                    .containsExactlyInAnyOrderElementsOf(MinionsPack.bedrockFiles());
        }
        assertThat(Files.readString(folder.resolve(MinionsPack.MAPPING))).contains("rainsminions:farmer_head");
    }
}
