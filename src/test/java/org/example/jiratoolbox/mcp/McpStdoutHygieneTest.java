package org.example.jiratoolbox.mcp;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class McpStdoutHygieneTest {

    @Test
    void noJavaSourceReferencesSystemOut() throws IOException {
        Path mainJava = Path.of("src/main/java");

        try (Stream<Path> files = Files.walk(mainJava)) {
            List<Path> offending = files
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(McpStdoutHygieneTest::containsSystemOut)
                    .toList();

            assertThat(offending)
                    .as("Production code under src/main/java must not reference System.out (would corrupt MCP stdio)")
                    .isEmpty();
        }
    }

    private static boolean containsSystemOut(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8).contains("System.out");
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + file, e);
        }
    }
}
