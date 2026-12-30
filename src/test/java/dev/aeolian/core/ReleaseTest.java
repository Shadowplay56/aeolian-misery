package dev.aeolian.core;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.junit.jupiter.api.Test;

class ReleaseTest {
    /** CurseForge refuses files with debug commands. They belong in DebugCommands in src/gametest, which is never part of the jar. */
    @Test
    void theJarHasNoDebugCommands() throws IOException {
        try (var file = Objects.requireNonNull(getClass().getResourceAsStream("/dev/aeolian/core/AeolianCommands.class"))) {
            assertFalse(new String(file.readAllBytes(), StandardCharsets.ISO_8859_1).contains("debug"));
        }
    }
}
