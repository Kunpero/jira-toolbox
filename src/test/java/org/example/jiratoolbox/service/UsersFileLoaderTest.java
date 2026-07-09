package org.example.jiratoolbox.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UsersFileLoaderTest {

    @Test
    void load_returnsBulletUsernames(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md");
        Files.writeString(file, """
                # Heading

                Some prose that should be ignored.

                - alice
                - bob
                - charlie

                More prose.
                """);

        List<String> users = new UsersFileLoader(file.toString()).load(null);

        assertThat(users).containsExactly("alice", "bob", "charlie");
    }

    @Test
    void load_stripsTrailingHtmlComment(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md");
        Files.writeString(file, """
                - alice  <!-- primary reviewer -->
                - bot.user  <!-- bot -->
                """);

        List<String> users = new UsersFileLoader(file.toString()).load(null);

        assertThat(users).containsExactly("alice", "bot.user");
    }

    @Test
    void load_fallsBackToConfiguredDefault_whenPathIsNull(@TempDir Path dir) throws IOException {
        Path defaultFile = dir.resolve("default.md");
        Files.writeString(defaultFile, "- alice\n- bob\n");

        List<String> users = new UsersFileLoader(defaultFile.toString()).load(null);

        assertThat(users).containsExactly("alice", "bob");
    }

    @Test
    void load_usesExplicitPath_overConfiguredDefault(@TempDir Path dir) throws IOException {
        Path defaultFile = dir.resolve("default.md");
        Files.writeString(defaultFile, "- default-user\n");
        Path explicitFile = dir.resolve("explicit.md");
        Files.writeString(explicitFile, "- explicit-user\n");

        List<String> users = new UsersFileLoader(defaultFile.toString()).load(explicitFile);

        assertThat(users).containsExactly("explicit-user");
    }

    @Test
    void load_throws_whenPathDoesNotExist(@TempDir Path dir) {
        Path missing = dir.resolve("missing.md");

        assertThatThrownBy(() -> new UsersFileLoader(missing.toString()).load(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Users file not found")
                .hasMessageContaining(missing.toString());
    }

    @Test
    void load_throws_whenPathIsDirectory(@TempDir Path dir) {
        assertThatThrownBy(() -> new UsersFileLoader(dir.toString()).load(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Users file path is a directory")
                .hasMessageContaining(dir.toString());
    }

    @Test
    void load_throws_whenFileContainsNoBullets(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("empty-list.md");
        Files.writeString(file, """
                # Heading
                Just a paragraph.
                Another paragraph.
                """);

        assertThatThrownBy(() -> new UsersFileLoader(file.toString()).load(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contains no usernames")
                .hasMessageContaining("expected lines starting with '- '");
    }

    @Test
    void load_throws_whenFileEmpty(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("empty.md");
        Files.writeString(file, "");

        assertThatThrownBy(() -> new UsersFileLoader(file.toString()).load(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("contains no usernames");
    }

    @Test
    void load_resolvesAbsolutePath(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md").toAbsolutePath();
        Files.writeString(file, "- alice\n");

        List<String> users = new UsersFileLoader("unused-default").load(file);

        assertThat(users).containsExactly("alice");
    }

    @Test
    void load_preservesOrderAndDuplicates(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md");
        Files.writeString(file, """
                - alice
                - bob
                - alice
                """);

        List<String> users = new UsersFileLoader(file.toString()).load(null);

        assertThat(users).containsExactly("alice", "bob", "alice");
    }

    @Test
    void load_preservesUsernameCase(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md");
        Files.writeString(file, """
                - alice
                - Rakhimbaev
                - MixedCase.User
                """);

        List<String> users = new UsersFileLoader(file.toString()).load(null);

        assertThat(users).containsExactly("alice", "Rakhimbaev", "MixedCase.User");
    }

    @Test
    void load_skipsBulletsThatAreEmptyOrOnlyAComment(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("users.md");
        Files.writeString(file, """
                - alice
                -
                -   <!-- nobody real -->
                - bob
                """);

        List<String> users = new UsersFileLoader(file.toString()).load(null);

        assertThat(users).containsExactly("alice", "bob");
    }
}
