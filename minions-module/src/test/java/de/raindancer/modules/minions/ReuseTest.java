package de.raindancer.modules.minions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * That the module does not rebuild what RainsCore already has, goes through its own rule rather than
 * deciding inline in the listener, and keeps the two promises minions make to the economy and the server.
 */
class ReuseTest {

    private static final Path ROOT = Path.of("src/main/java/de/raindancer/modules/minions");

    private record Source(String name, String body) {
    }

    private static String code(String source) {
        return source.replaceAll("(?s)/\\*.*?\\*/", " ").replaceAll("(?m)//.*$", " ");
    }

    private static List<Source> module() {
        try (Stream<Path> files = Files.walk(ROOT)) {
            List<Source> found = new ArrayList<>();
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                found.add(new Source(ROOT.relativize(file).toString(), code(Files.readString(file))));
            }
            return found;
        } catch (IOException unreadable) {
            throw new AssertionError("could not read the module", unreadable);
        }
    }

    private static Map<String, String> wheelsAlreadyRound() {
        Map<String, String> forbidden = new LinkedHashMap<>();

        forbidden.put("getScheduler()", "de.raindancer.core.platform.util.Scheduling");
        forbidden.put("runTaskLater", "Scheduling.entityLater / globalLater");
        forbidden.put("runTaskTimer", "Scheduling.asyncTimer / globalTimer");
        forbidden.put("BukkitRunnable", "Scheduling, which handles Folia");

        forbidden.put("saveDefaultConfig", "context.settings(MinionsSettings.class, ...)");
        forbidden.put("reloadConfig()", "SettingsStore.load, through ReloadService");
        forbidden.put("getConfig()", "the MinionsSettings snapshot");

        forbidden.put("getLogger()", "context.log(), which is this module's channel in the shared file");
        forbidden.put("System.out.print", "context.log()");

        forbidden.put("messages.load(", "Messages.defineFrom — load() throws away Core's own wording");

        // A store hand-rolling YamlConfiguration would lose the write-to-a-temporary-then-move
        // guarantee YamlStore already gives every other store in this project.
        forbidden.put("new YamlConfiguration()", "de.raindancer.core.data.store.YamlStore");

        return forbidden;
    }

    @Test
    @DisplayName("the scan reads the module, so it cannot pass by looking at nothing")
    void theScanIsNotVacuous() {
        assertThat(module()).hasSizeGreaterThan(8);
        assertThat(module()).anyMatch(source -> source.name().endsWith("MinionsModule.java"));
    }

    @Test
    @DisplayName("nothing here is a second copy of something Core already owns")
    void nothingIsReinvented() {
        List<String> reinvented = new ArrayList<>();
        for (Source source : module()) {
            for (Map.Entry<String, String> wheel : wheelsAlreadyRound().entrySet()) {
                if (source.body().contains(wheel.getKey())) {
                    reinvented.add(source.name() + " uses '" + wheel.getKey()
                            + "' — use " + wheel.getValue());
                }
            }
        }
        assertThat(reinvented).isEmpty();
    }

    @Test
    @DisplayName("placing goes through PlacementRule, not an inline comparison")
    void placingGoesThroughTheRule() {
        Source listener = module().stream()
                .filter(source -> source.name().endsWith("PlaceListener.java"))
                .findFirst()
                .orElseThrow(() -> new AssertionError("the place listener is gone"));

        assertThat(listener.body())
                .as("the refusal must be askable speculatively through PlacementRule, the same way a screen "
                        + "greys a button before anybody has done anything")
                .contains("rule.refusal(");
        assertThat(listener.body())
                .as("HIGH, not MONITOR: a MONITOR handler that cancels the event is the classic way to have no "
                        + "effect at all")
                .contains("EventPriority.HIGH");
        assertThat(listener.body())
                .as("a click a claim already refused is not ours to place a minion with")
                .contains("ignoreCancelled = true");
    }

    @Test
    @DisplayName("minions change blocks directly, never by breaking them as a player: no job pays, no skill levels")
    void noFakeBreaks() {
        for (Source source : module()) {
            assertThat(source.body()).as(source.name()).doesNotContain("breakNaturally")
                    .doesNotContain("new BlockBreakEvent").doesNotContain("breakBlock(");
        }
    }

    @Test
    @DisplayName("a minion never keeps a chunk loaded")
    void noChunkLoading() {
        for (Source source : module()) {
            assertThat(source.body()).as(source.name()).doesNotContain("setChunkForceLoaded")
                    .doesNotContain("addPluginChunkTicket").doesNotContain("getChunkAt(");
        }
    }
}
