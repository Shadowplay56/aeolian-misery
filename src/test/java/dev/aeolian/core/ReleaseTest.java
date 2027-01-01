package dev.aeolian.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.module.ModuleDescriptor.Version;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

class ReleaseTest {
    /** CurseForge refuses files with debug commands. They belong in DebugCommands in src/gametest, which is never part of the jar. */
    @Test
    void theJarHasNoDebugCommands() throws IOException {
        try (var file = Objects.requireNonNull(getClass().getResourceAsStream("/dev/aeolian/core/AeolianCommands.class"))) {
            assertFalse(new String(file.readAllBytes(), StandardCharsets.ISO_8859_1).contains("debug"));
        }
    }

    /** NeoForge compares the mod with update.json on GitHub. That must not send players to a version they can't get yet. */
    @Test
    void theUpdateCheckNamesNoVersionNewerThanThis() throws IOException {
        Properties project = new Properties();
        try (var file = Files.newBufferedReader(Path.of("gradle.properties"))) {
            project.load(file);
        }
        String update = Files.readString(Path.of("update.json"));
        String newest = find(update, project.getProperty("minecraft_version") + "-recommended");
        assertEquals(newest, find(update, project.getProperty("minecraft_version") + "-latest"));
        assertTrue(Version.parse(newest).compareTo(Version.parse(project.getProperty("mod_version"))) <= 0, newest + " is not out yet");
        assertFalse(find(update, newest).isBlank(), "what is new in " + newest);
    }

    private static String find(String json, String key) {
        var match = Pattern.compile("\"" + Pattern.quote(key) + "\": \"([^\"]*)\"").matcher(json);
        assertTrue(match.find(), key + " is missing");
        return match.group(1);
    }
}
