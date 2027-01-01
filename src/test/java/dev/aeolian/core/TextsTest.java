package dev.aeolian.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The game shows the bare key when a text is missing, and nothing else complains. */
class TextsTest {
    private static final Pattern KEY = Pattern.compile("\"(aeolian\\.[a-z_]+\\.[a-z_.]*[a-z_])\"");
    private static final Pattern COMMENT = Pattern.compile("(?s)/\\*.*?\\*/");
    private static final Pattern PAGE = Pattern.compile("page\\(jei, \"([a-z_]+)\"");

    @Test
    void everyTextTheCodeAsksForIsThere() throws IOException {
        // The first three are put together by the code.
        Set<String> used = new TreeSet<>(Set.of("aeolian.steel.soft_lost", "aeolian.steel.cold_lost", "aeolian.wind_furnace.spoilt_lost"));
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String code = COMMENT.matcher(Files.readString(file)).replaceAll("");
                KEY.matcher(code).results().forEach(match -> used.add(match.group(1)));
                PAGE.matcher(code).results().forEach(match -> used.add("aeolian.jei." + match.group(1)));
            }
        }
        assertTrue(used.contains("aeolian.steel.needs_steel") && used.contains("aeolian.jei.quenching"), "the search should find keys: " + used);
        String texts = Files.readString(Path.of("src/main/resources/assets/aeolian/lang/en_us.json"));
        used.removeIf(key -> texts.contains("\"" + key + "\":"));
        assertEquals(Set.of(), used, "texts missing in en_us.json");
    }
}
