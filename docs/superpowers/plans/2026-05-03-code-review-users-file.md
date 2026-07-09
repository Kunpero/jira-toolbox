# Code-Review Users File Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the hardcoded BNPL user list out of `CodeReviewService` into a markdown file (`config/usersBNPL.md`), and let CLI/MCP callers point at any users file via `--usersFile` / `usersFile`.

**Architecture:** A new `UsersFileLoader` Spring component reads a markdown bullet list and returns `List<String>`. Both entry points (`CliRunner`, `JiraToolboxMcpTools`) call the loader and pass the resulting list into `CodeReviewService.prepareReport(start, end, users)`. The default path is `config/usersBNPL.md`, injected via `@Value("${jiraToolbox.usersFile:config/usersBNPL.md}")` — same pattern as `ArchivePathResolver`.

**Tech Stack:** Spring Boot 3.5.3, Java 17, JUnit 5, Mockito, AssertJ, Maven (`./mvnw`).

**Source of truth:** Full design lives in [`docs/superpowers/specs/2026-05-03-code-review-users-file-design.md`](../specs/2026-05-03-code-review-users-file-design.md). This plan is the executable shape of that spec.

**Test commands** (used throughout):
- All tests: `./mvnw test`
- Single class: `./mvnw test -Dtest=ClassName`
- Single method: `./mvnw test -Dtest=ClassName#methodName`

**Commit-message convention:** short imperative, no `Co-Authored-By` (matches existing `git log` style — `add ...`, `extract ...`, `disable ...`).

---

## Task 1: Add the default users file

**Files:**
- Create: `config/usersBNPL.md`

**Why first:** Tasks 3-5 wire the loader up in production code; they will fail the smoke tests if the default file is missing. Putting the file in place first lets every later task run the full suite cleanly.

- [ ] **Step 1: Create the file**

Write the following to `config/usersBNPL.md` (verbatim — same usernames as today, in the same order):

```markdown
# BNPL team users

Usernames are Bitbucket logins. Lines starting with `- ` are parsed; everything else is ignored.

- kulich
- pantileev
- Rakhimbaev
- e.osokin
- v.niiazov
- a.podushko
- ai.jira  <!-- bot account; included for completeness, filtered out at analysis time -->
```

- [ ] **Step 2: Verify the file is in place**

Run: `ls config/usersBNPL.md && wc -l config/usersBNPL.md`
Expected: file exists, 11 lines.

- [ ] **Step 3: Commit**

```bash
git add config/usersBNPL.md
git commit -m "add config/usersBNPL.md as default code-review users list"
```

---

## Task 2: Build `UsersFileLoader` (TDD)

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/service/UsersFileLoader.java`
- Test: `src/test/java/org/example/jiratoolbox/service/UsersFileLoaderTest.java`

This task is fully self-contained — `UsersFileLoader` has no callers yet. We add it, test it, commit it.

- [ ] **Step 1: Write the failing test class**

Create `src/test/java/org/example/jiratoolbox/service/UsersFileLoaderTest.java`:

```java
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

    @TempDir
    Path tmp;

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
}
```

- [ ] **Step 2: Run the test class — expect compile failure**

Run: `./mvnw test -Dtest=UsersFileLoaderTest`
Expected: BUILD FAILURE — `UsersFileLoader` class does not exist (compilation error).

- [ ] **Step 3: Create the loader**

Create `src/main/java/org/example/jiratoolbox/service/UsersFileLoader.java`:

```java
package org.example.jiratoolbox.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class UsersFileLoader {

    private static final String BULLET_PREFIX = "- ";
    private static final String HTML_COMMENT_OPEN = "<!--";

    private final Path defaultPath;

    public UsersFileLoader(@Value("${jiraToolbox.usersFile:config/usersBNPL.md}") String defaultPath) {
        this.defaultPath = Path.of(defaultPath);
    }

    public List<String> load(Path explicitPath) {
        Path path = (explicitPath != null) ? explicitPath : defaultPath;

        if (!Files.exists(path)) {
            throw new IllegalArgumentException("Users file not found: " + path);
        }
        if (Files.isDirectory(path)) {
            throw new IllegalArgumentException("Users file path is a directory: " + path);
        }

        List<String> lines;
        try {
            lines = Files.readAllLines(path);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read users file " + path + ": " + ex.getMessage(), ex);
        }

        List<String> users = new ArrayList<>();
        for (String raw : lines) {
            String trimmed = raw.trim();
            if (!trimmed.startsWith(BULLET_PREFIX)) {
                continue;
            }
            String afterDash = trimmed.substring(BULLET_PREFIX.length());
            int commentStart = afterDash.indexOf(HTML_COMMENT_OPEN);
            String name = (commentStart >= 0) ? afterDash.substring(0, commentStart) : afterDash;
            name = name.trim();
            if (!name.isEmpty()) {
                users.add(name);
            }
        }

        if (users.isEmpty()) {
            throw new IllegalArgumentException("Users file " + path
                    + " contains no usernames (expected lines starting with '- '). Add at least one entry.");
        }

        log.debug("Loaded {} users from {}", users.size(), path);
        return users;
    }
}
```

- [ ] **Step 4: Run the test class — expect all green**

Run: `./mvnw test -Dtest=UsersFileLoaderTest`
Expected: BUILD SUCCESS, 10 tests, 0 failures.

- [ ] **Step 5: Run the full suite — make sure nothing else regressed**

Run: `./mvnw test`
Expected: BUILD SUCCESS, all existing tests still green (loader not yet wired in).

- [ ] **Step 6: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/UsersFileLoader.java \
        src/test/java/org/example/jiratoolbox/service/UsersFileLoaderTest.java
git commit -m "add UsersFileLoader for parsing markdown user lists"
```

---

## Task 3: Refactor `CodeReviewService.prepareReport` to take `List<String> users`, wire both callers to the loader

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/service/CodeReviewService.java`
- Modify: `src/main/java/org/example/jiratoolbox/cli/CliRunner.java`
- Modify: `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`
- Modify: `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java`
- Modify: `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java`

The service stops owning the user list. Both entry points call `usersFileLoader.load(null)` for now (uses the default file from Task 1) — no flag/param yet. Behavior is identical to today because the default file holds the same 7 names. Flag/param plumbing comes in Tasks 4-5.

- [ ] **Step 1: Update `CliRunnerTest` to expect the new signature and loader interaction**

Replace the contents of `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java` with:

```java
package org.example.jiratoolbox.cli;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CliRunnerTest {

    private static final String KANBAN_PATH = "archive/jira_data_test.json";

    @Mock
    private KanbanDataService kanbanDataService;

    @Mock
    private CodeReviewService codeReviewService;

    @Mock
    private ArchivePathResolver archivePaths;

    @Mock
    private UsersFileLoader usersFileLoader;

    @Test
    void reviewLoadsUsersFromDefaultAndRoutesToCodeReviewService() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice", "bob"));
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03");

        verify(codeReviewService).prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("alice", "bob"));
        verifyNoInteractions(kanbanDataService);
    }

    @Test
    void kanbanWithoutExcludeLabelsUsesBaseFilterOnly() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03");

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq(KANBAN_PATH),
                eq(KanbanDefaults.BASE_FILTER));
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void kanbanWithExcludeLabelsAppendsToFilter() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);
        String exclude = "(labels not in (new_developer,outlier) or labels is empty)";

        runner.run(
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--excludeLabels", exclude);

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq(KANBAN_PATH),
                eq(KanbanDefaults.BASE_FILTER + " and " + exclude));
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }
}
```

- [ ] **Step 2: Update `JiraToolboxMcpToolsTest` to expect the new signature and loader interaction**

In `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java`:

Replace the existing imports and field/setUp block to add the loader mock and updated constructor. The full file replacement:

```java
package org.example.jiratoolbox.mcp;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JiraToolboxMcpToolsTest {

    @Mock CodeReviewService codeReviewService;
    @Mock KanbanDataService kanbanDataService;
    @Mock ArchivePathResolver archivePaths;
    @Mock UsersFileLoader usersFileLoader;

    JiraToolboxMcpTools tools;

    @BeforeEach
    void setUp() {
        tools = new JiraToolboxMcpTools(codeReviewService, kanbanDataService, archivePaths, usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_returnsResultWithFilePaths() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice", "bob"));
        Path written = Path.of("/abs/archive/2026-04-30/code_review_2026-04-30.csv");
        when(codeReviewService.prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("alice", "bob")))
                .thenReturn(List.of(written));

        ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03");

        assertThat(result.reportType()).isEqualTo("code_review");
        assertThat(result.startDate()).isEqualTo("2025-10-01");
        assertThat(result.toDate()).isEqualTo("2026-03-03");
        assertThat(result.extraJql()).isNull();
        assertThat(result.files()).containsExactly(written.toString());
    }

    @Test
    void generateCodeReviewReport_rejectsInvalidStartDate() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("not-a-date", "2026-03-03"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("not-a-date");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_rejectsInvalidToDate() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2025-10-01", "bogus"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("bogus");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_rejectsInvertedRange() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2026-03-03", "2025-10-01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be on or after startDate");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_wrapsNetworkErrorWithFortiClientHint() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice"));
        when(codeReviewService.prepareReport(any(), any(), any()))
                .thenThrow(new ResourceAccessException("I/O error on GET request: connection refused"));

        assertThatThrownBy(() -> tools.generateCodeReviewReport("2025-10-01", "2026-03-03"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FortiClient")
                .hasMessageContaining("connection refused")
                .hasCauseInstanceOf(ResourceAccessException.class);
    }

    @Test
    void generateKanbanReport_wrapsNetworkErrorWithFortiClientHint() {
        when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_2026-04-30.json");
        when(kanbanDataService.getProjectData(any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("I/O error on GET request: timeout"));

        assertThatThrownBy(() -> tools.generateKanbanReport("2025-10-01", "2026-03-03", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FortiClient")
                .hasMessageContaining("timeout")
                .hasCauseInstanceOf(ResourceAccessException.class);
    }
}
```

> **Note:** if the original `JiraToolboxMcpToolsTest` contains additional test methods beyond what's shown above (the original file had ~6 tests; this snapshot shows what they look like *after* update), keep the structure but apply the same three changes everywhere: (1) add `@Mock UsersFileLoader usersFileLoader`, (2) include it in the `tools = new JiraToolboxMcpTools(...)` constructor, (3) any test that exercises the code-review path must also stub `usersFileLoader.load(...)` and update the `prepareReport` call/verify to the 3-arg signature.

- [ ] **Step 3: Run the failing tests — expect compile failure**

Run: `./mvnw test`
Expected: BUILD FAILURE — both test classes reference the new constructor parameter and the new 3-arg `prepareReport` signature, neither of which exists yet.

- [ ] **Step 4: Update `CodeReviewService.prepareReport` signature and remove the hardcoded list**

Edit `src/main/java/org/example/jiratoolbox/service/CodeReviewService.java`:

Change the method signature from:
```java
public List<Path> prepareReport(LocalDate startDate, LocalDate toDate) throws IOException {
    ...
    List<String> users = List.of("kulich", "pantileev", "Rakhimbaev",
            "e.osokin", "v.niiazov", "a.podushko", "ai.jira");
    ...
}
```
to:
```java
public List<Path> prepareReport(LocalDate startDate, LocalDate toDate, List<String> users) throws IOException {
    if (users == null || users.isEmpty()) {
        throw new IllegalArgumentException("users must not be empty");
    }
    ...
}
```

Concretely:
- The line `List<String> users = List.of("kulich", "pantileev", "Rakhimbaev", "e.osokin", "v.niiazov", "a.podushko", "ai.jira");` is **deleted**.
- The defensive check is added as the very first lines inside the method, before the `List<Pair<String, String>> repositories = ...` line.
- The `List<Pair<String, String>> repositories = ...` block (current lines 45-47) stays unchanged.

- [ ] **Step 5: Update `CliRunner` to inject `UsersFileLoader` and pass `users` to `prepareReport`**

Replace `src/main/java/org/example/jiratoolbox/cli/CliRunner.java` with:

```java
package org.example.jiratoolbox.cli;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@Profile("cli")
@RequiredArgsConstructor
@Slf4j
public class CliRunner implements CommandLineRunner {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final KanbanDataService kanbanDataService;
    private final CodeReviewService codeReviewService;
    private final ArchivePathResolver archivePaths;
    private final UsersFileLoader usersFileLoader;

    @Override
    public void run(String... args) throws IOException {
        CliArguments cli;
        try {
            cli = CliArgumentParser.parse(args, DATE_FORMATTER);
        } catch (CliParsingException e) {
            log.error(e.getMessage());
            log.error(CliArgumentParser.usage());
            throw new IllegalArgumentException(e.getMessage(), e);
        }

        if (cli.type() == ExecutionType.REVIEW) {
            List<String> users = usersFileLoader.load(null);
            codeReviewService.prepareReport(cli.startDate(), cli.toDate(), users);
            return;
        }

        String filter = KanbanDefaults.BASE_FILTER;
        if (cli.excludeLabels() != null && !cli.excludeLabels().isBlank()) {
            filter = filter + " and " + cli.excludeLabels();
        }
        kanbanDataService.getProjectData(cli.startDate(), cli.toDate(), archivePaths.kanbanReportPath(), filter);
    }
}
```

> The `usersFileLoader.load(null)` call uses the configured default (from Task 1's `config/usersBNPL.md`). Task 5 replaces `null` with the parsed CLI argument.

- [ ] **Step 6: Update `JiraToolboxMcpTools` to inject `UsersFileLoader` and pass `users` to `prepareReport`**

In `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`:

Add the field (just below the existing `archivePaths` field):

```java
    private final UsersFileLoader usersFileLoader;
```

Add the import:
```java
import org.example.jiratoolbox.service.UsersFileLoader;
```

In `generateCodeReviewReport(...)`, replace the `written = codeReviewService.prepareReport(start, end);` block with:

```java
        log.info("Generating code-review report from {} to {}", start, end);
        List<Path> written;
        try {
            List<String> users = usersFileLoader.load(null);
            written = codeReviewService.prepareReport(start, end, users);
        } catch (ResourceAccessException ex) {
            throw upstreamUnreachable(ex);
        }
```

> The `null` argument is the temporary value — Task 4 introduces the `usersFile` `@ToolParam` and replaces it.

- [ ] **Step 7: Run the full suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS — `UsersFileLoaderTest` (10) + updated `CliRunnerTest` (3) + updated `JiraToolboxMcpToolsTest` (6) all green; existing `CliArgumentParserTest`, profile smoke tests, hygiene test all green.

- [ ] **Step 8: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/CodeReviewService.java \
        src/main/java/org/example/jiratoolbox/cli/CliRunner.java \
        src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java \
        src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java \
        src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java
git commit -m "thread users list through prepareReport via UsersFileLoader"
```

---

## Task 4: Add `usersFile` MCP `@ToolParam`

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`
- Modify: `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java`

The MCP tool gains an optional `usersFile` parameter that overrides the default file. The `@Tool` description is updated so the agent knows about it.

- [ ] **Step 1: Write failing tests for the explicit-path and blank-string cases**

Append the following test methods to `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java` (inside the `JiraToolboxMcpToolsTest` class, before the closing brace):

```java
    @Test
    void generateCodeReviewReport_passesExplicitPath_whenUsersFileProvided() throws IOException {
        when(usersFileLoader.load(Path.of("/tmp/team.md"))).thenReturn(List.of("carol"));
        when(codeReviewService.prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("carol")))
                .thenReturn(List.of(Path.of("/abs/archive/x.csv")));

        ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03", "/tmp/team.md");

        assertThat(result.files()).containsExactly("/abs/archive/x.csv");
    }

    @Test
    void generateCodeReviewReport_passesNullPath_whenUsersFileBlank() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("dan"));
        when(codeReviewService.prepareReport(any(), any(), eq(List.of("dan"))))
                .thenReturn(List.of(Path.of("/abs/archive/y.csv")));

        tools.generateCodeReviewReport("2025-10-01", "2026-03-03", "   ");

        verify(usersFileLoader).load(isNull());
    }

    @Test
    void generateCodeReviewReport_passesNullPath_whenUsersFileNull() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("eve"));
        when(codeReviewService.prepareReport(any(), any(), eq(List.of("eve"))))
                .thenReturn(List.of(Path.of("/abs/archive/z.csv")));

        tools.generateCodeReviewReport("2025-10-01", "2026-03-03", null);

        verify(usersFileLoader).load(isNull());
    }
```

Also update the existing `generateCodeReviewReport_returnsResultWithFilePaths` test to call the new 3-arg overload by passing `null` for `usersFile`. Change the call from:
```java
ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03");
```
to:
```java
ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03", null);
```
…and similarly update the call in `generateCodeReviewReport_wrapsNetworkErrorWithFortiClientHint`.

The three date-validation tests (`rejectsInvalidStartDate`, `rejectsInvalidToDate`, `rejectsInvertedRange`) also need the third argument. Pass `null` for each.

- [ ] **Step 2: Run the test class — expect compile failure**

Run: `./mvnw test -Dtest=JiraToolboxMcpToolsTest`
Expected: BUILD FAILURE — `generateCodeReviewReport(String, String, String)` does not exist.

- [ ] **Step 3: Add the `usersFile` parameter to the MCP tool**

In `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`:

Replace the entire `generateCodeReviewReport` method (and its `@Tool` annotation) with:

```java
    @Tool(name = "generate_code_review_report",
            description = "Generates a code-review report for the configured repositories and the supplied users between the given dates. " +
            "The users come from a markdown file containing one bullet per username (lines starting with '- '); " +
            "pass an explicit path via 'usersFile', or omit it to fall back to the configured default (config/usersBNPL.md). " +
            "Writes per-user JSON files plus a CSV summary into the archive directory and returns their paths. " +
            "Does not return report contents inline — read the files separately to inspect them.")
    public ReportResult generateCodeReviewReport(
            @ToolParam(description = "Start of range (inclusive), ISO yyyy-MM-dd") String startDate,
            @ToolParam(description = "End of range (inclusive), ISO yyyy-MM-dd") String toDate,
            @ToolParam(required = false, description = "Optional path to a markdown file with usernames as '- <name>' bullets. " +
                    "Omit or leave blank to use the configured default (config/usersBNPL.md).") String usersFile) throws IOException {

        LocalDate start = parseDate("startDate", startDate);
        LocalDate end = parseDate("toDate", toDate);
        requireOrderedRange(start, end);

        Path explicitPath = (usersFile == null || usersFile.isBlank()) ? null : Path.of(usersFile);

        log.info("Generating code-review report from {} to {} (usersFile={})", start, end, explicitPath);
        List<Path> written;
        try {
            List<String> users = usersFileLoader.load(explicitPath);
            written = codeReviewService.prepareReport(start, end, users);
        } catch (ResourceAccessException ex) {
            throw upstreamUnreachable(ex);
        }
        log.info("Generated code-review report with {} file(s)", written.size());

        return new ReportResult(
                "code_review",
                startDate,
                toDate,
                null,
                written.stream().map(Path::toString).toList());
    }
```

- [ ] **Step 4: Run the test class**

Run: `./mvnw test -Dtest=JiraToolboxMcpToolsTest`
Expected: BUILD SUCCESS, all tests green.

- [ ] **Step 5: Run the full suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS, all tests green.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java \
        src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java
git commit -m "add usersFile param to generate_code_review_report MCP tool"
```

---

## Task 5: Add `--usersFile` / `-u` flag to the CLI

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/cli/CliArguments.java`
- Modify: `src/main/java/org/example/jiratoolbox/cli/CliArgumentParser.java`
- Modify: `src/main/java/org/example/jiratoolbox/cli/CliRunner.java`
- Modify: `src/test/java/org/example/jiratoolbox/cli/CliArgumentParserTest.java`
- Modify: `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java`

The CLI gains an optional `--usersFile` / `-u` flag (REVIEW only). The runner uses it to override the loader's default.

- [ ] **Step 1: Update `CliArguments` record**

Replace `src/main/java/org/example/jiratoolbox/cli/CliArguments.java` with:

```java
package org.example.jiratoolbox.cli;

import java.nio.file.Path;
import java.time.LocalDate;

public record CliArguments(
        ExecutionType type,
        LocalDate startDate,
        LocalDate toDate,
        String excludeLabels,
        Path usersFile
) {
}
```

- [ ] **Step 2: Add failing tests for `--usersFile` parsing**

Append the following test methods to `src/test/java/org/example/jiratoolbox/cli/CliArgumentParserTest.java` (before the closing brace), and add `import java.nio.file.Path;` to the imports:

```java
    @Test
    void parsesUsersFileWithLongFlag() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "config/usersBNPL.md"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isEqualTo(Path.of("config/usersBNPL.md"));
    }

    @Test
    void parsesUsersFileWithShortFlag() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "-t", "review",
                "-s", "2025-10-01",
                "-e", "2026-03-03",
                "-u", "/abs/team.md"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isEqualTo(Path.of("/abs/team.md"));
    }

    @Test
    void usersFileIsNullWhenFlagOmitted() {
        CliArguments args = CliArgumentParser.parse(new String[]{
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03"
        }, DATE_FORMATTER);

        assertThat(args.usersFile()).isNull();
    }

    @Test
    void rejectsUsersFileForKanban() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "config/usersBNPL.md"
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--usersFile is only supported for review");
    }

    @Test
    void rejectsUsersFileForKanbanWhenValueIsBlankAfterTrim() {
        assertThatThrownBy(() -> CliArgumentParser.parse(new String[]{
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "   "
        }, DATE_FORMATTER))
                .isInstanceOf(CliParsingException.class)
                .hasMessageContaining("--usersFile is only supported for review");
    }
```

No existing test in this file constructs a `CliArguments` record directly (they all read accessors off `parse(...)`'s return value), so no other modifications are needed.

- [ ] **Step 3: Run the parser test class — expect compile/runtime failures**

Run: `./mvnw test -Dtest=CliArgumentParserTest`
Expected: BUILD FAILURE — parser does not yet recognize `--usersFile`/`-u`, the `usersFile()` accessor doesn't exist (compile error from updated record), or the new tests fail at runtime once the record compiles.

- [ ] **Step 4: Update `CliArgumentParser` to recognize the new flag**

Replace `src/main/java/org/example/jiratoolbox/cli/CliArgumentParser.java` with:

```java
package org.example.jiratoolbox.cli;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

public final class CliArgumentParser {

    private CliArgumentParser() {
    }

    public static CliArguments parse(String[] rawArgs, DateTimeFormatter formatter) {
        Map<String, String> values = new HashMap<>();

        for (int i = 0; i < rawArgs.length; i += 2) {
            String key = rawArgs[i];
            if (!isSupportedKey(key)) {
                throw new CliParsingException("Unknown argument: " + key);
            }
            if (i + 1 >= rawArgs.length) {
                throw new CliParsingException("Missing value for argument: " + key);
            }
            String canonical = normalizeKey(key);
            if (values.containsKey(canonical)) {
                throw new CliParsingException("Duplicate argument: " + canonical);
            }
            values.put(canonical, rawArgs[i + 1].trim());
        }

        String typeValue = required(values, "--type");
        String startDateValue = required(values, "--startDate");
        String toDateValue = required(values, "--toDate");

        ExecutionType type = ExecutionType.fromCliValue(typeValue);
        LocalDate startDate = parseDate("--startDate", startDateValue, formatter);
        LocalDate toDate = parseDate("--toDate", toDateValue, formatter);
        if (startDate.isAfter(toDate)) {
            throw new CliParsingException(
                    "--startDate must be on or before --toDate (got " + startDate + " .. " + toDate + ")");
        }

        if (type == ExecutionType.REVIEW && values.containsKey("--excludeLabels")) {
            throw new CliParsingException("--excludeLabels is only supported for kanban");
        }
        if (type == ExecutionType.KANBAN && values.containsKey("--usersFile")) {
            throw new CliParsingException("--usersFile is only supported for review");
        }

        String excludeLabels = values.get("--excludeLabels");
        if (excludeLabels != null && excludeLabels.isEmpty()) {
            excludeLabels = null;
        }

        String usersFileValue = values.get("--usersFile");
        Path usersFile = (usersFileValue != null && !usersFileValue.isEmpty()) ? Path.of(usersFileValue) : null;

        return new CliArguments(type, startDate, toDate, excludeLabels, usersFile);
    }

    public static String usage() {
        return """
                Usage:
                  --type|-t <review|kanban> --startDate|-s <yyyy-MM-dd> --toDate|-e <yyyy-MM-dd> [--excludeLabels|-x <jql-fragment>] [--usersFile|-u <path>]

                Date range: --startDate|-s must be on or before --toDate|-e (inclusive on both ends).
                --excludeLabels is only supported for kanban; --usersFile is only supported for review.
                --usersFile points at a markdown file with one '- <username>' bullet per line; defaults to config/usersBNPL.md when omitted.

                Examples:
                  --type review --startDate 2025-10-01 --toDate 2026-03-03
                  --type review --startDate 2025-10-01 --toDate 2026-03-03 --usersFile config/usersBNPL.md
                  --type kanban --startDate 2025-10-01 --toDate 2026-03-03 --excludeLabels '(labels not in (new_developer,outlier) or labels is empty)'
                """;
    }

    private static boolean isSupportedKey(String key) {
        return key.equals("--type") || key.equals("-t")
                || key.equals("--startDate") || key.equals("-s")
                || key.equals("--toDate") || key.equals("-e")
                || key.equals("--excludeLabels") || key.equals("-x")
                || key.equals("--usersFile") || key.equals("-u");
    }

    private static String normalizeKey(String key) {
        return switch (key) {
            case "-t" -> "--type";
            case "-s" -> "--startDate";
            case "-e" -> "--toDate";
            case "-x" -> "--excludeLabels";
            case "-u" -> "--usersFile";
            default -> key;
        };
    }

    private static String required(Map<String, String> values, String key) {
        if (!values.containsKey(key)) {
            throw new CliParsingException("Missing required argument: " + key);
        }
        return values.get(key);
    }

    private static LocalDate parseDate(String key, String value, DateTimeFormatter formatter) {
        try {
            return LocalDate.parse(value, formatter);
        } catch (DateTimeParseException ex) {
            throw new CliParsingException("Invalid date for " + key + ": " + value);
        }
    }
}
```

- [ ] **Step 5: Update `CliRunner` to forward the parsed flag to the loader**

In `src/main/java/org/example/jiratoolbox/cli/CliRunner.java`, change the REVIEW branch line:

```java
            List<String> users = usersFileLoader.load(null);
```
to:
```java
            List<String> users = usersFileLoader.load(cli.usersFile());
```

- [ ] **Step 6: Update `CliRunnerTest` to cover the explicit-path case**

Append the following test method to `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java` (before the closing brace), and add the import `import java.nio.file.Path;`:

```java
    @Test
    void reviewWithUsersFileFlagPassesParsedPathToLoader() throws IOException {
        when(usersFileLoader.load(Path.of("/tmp/team.md"))).thenReturn(List.of("carol"));
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "/tmp/team.md");

        verify(codeReviewService).prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("carol"));
    }
```

Also update the existing `reviewLoadsUsersFromDefaultAndRoutesToCodeReviewService` test if it asserted `load(isNull())` strictly — that assertion is still valid (no flag, the runner now passes `cli.usersFile()` which is `null`).

- [ ] **Step 7: Run the full suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS, all tests green including the 5 new parser tests and the new runner test.

- [ ] **Step 8: Manual smoke (optional but recommended)**

Run the CLI with the default file:
```bash
./mvnw -q -DskipTests package
java -jar target/jira-toolbox-0.0.1-SNAPSHOT.jar --spring.profiles.active=cli --type review --startDate 2025-10-01 --toDate 2025-10-02
```
Expect the run to start (it will hit Bitbucket and may fail without VPN — that's fine; what we're checking is that the loader is invoked, the default file is read, and the date validation passes). Look for log line `Loaded 7 users from config/usersBNPL.md` (DEBUG-level — enable via `--logging.level.org.example.jiratoolbox.service.UsersFileLoader=DEBUG` if needed).

- [ ] **Step 9: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/cli/CliArguments.java \
        src/main/java/org/example/jiratoolbox/cli/CliArgumentParser.java \
        src/main/java/org/example/jiratoolbox/cli/CliRunner.java \
        src/test/java/org/example/jiratoolbox/cli/CliArgumentParserTest.java \
        src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java
git commit -m "add --usersFile CLI flag for review reports"
```

---

## Task 6: Update user manuals

**Files:**
- Modify: `docs/cli-user-manual.md`
- Modify: `docs/mcp-user-manual.md`

- [ ] **Step 1: Update the `docs/cli-user-manual.md` flags table**

In the table under "## Required and optional flags" (currently the last row is `--excludeLabels`/`-x`), add a new row immediately below it. Replace:

```markdown
| `--excludeLabels`| `-x`  | no       | **Kanban only:** extra JQL fragment (see below) |
```

with:

```markdown
| `--excludeLabels`| `-x`  | no       | **Kanban only:** extra JQL fragment (see below) |
| `--usersFile`    | `-u`  | no       | **Review only:** path to the markdown users file (see below) |
```

- [ ] **Step 2: Add a `--usersFile` section to `docs/cli-user-manual.md`**

Immediately after the `## `--excludeLabels` / `-x` (kanban)` section (and before `## Example commands`), insert:

```markdown
## `--usersFile` / `-u` (review)

- **Only valid when** `--type` is `review`. For `kanban`, passing this flag is rejected.
- The value is a path to a markdown file. Each line starting with `- ` is treated as one Bitbucket username; blank lines, headings, and prose are ignored. HTML-style comments (`<!-- ... -->`) on a bullet line are stripped before the username is taken.
- When the flag is omitted, the CLI falls back to `config/usersBNPL.md` (relative to the JVM's working directory). Override the default path with `--jiraToolbox.usersFile=/absolute/path` if you want a different fallback without supplying `--usersFile` on every run.
- Example file:

  ```markdown
  - kulich
  - pantileev
  - ai.jira  <!-- bot -->
  ```

- The file must contain at least one valid bullet — empty files or files with only headings/prose fail with `Users file <path> contains no usernames`.
```

- [ ] **Step 3: Add a review example to `docs/cli-user-manual.md`**

In the `## Example commands` section, immediately after the existing **Review report** code block, add a second review example:

```markdown
**Review report against a specific users file**

```bash
java -jar jira-toolbox.jar --type review --startDate 2025-10-01 --toDate 2026-03-03 \
  --usersFile config/usersBNPL.md
```
```

> Note: this example is wrapped in a triple-backtick block; when copying into the manual, drop the outer fence and keep only the inner one (the manual already uses ```bash blocks elsewhere).

- [ ] **Step 4: Add error-table rows to `docs/cli-user-manual.md`**

In the `## Common errors and fixes` table, immediately after the existing `--excludeLabels is only supported for kanban` row, add:

```markdown
| `--usersFile is only supported for review` | `-u` / `--usersFile` with `kanban` | Drop the flag for kanban, or switch to `review`. |
| `Users file not found: …`              | Path passed to `--usersFile` (or the default) does not exist | Check the path; create the file or pass an existing one. |
| `Users file path is a directory: …`    | Path resolves to a directory, not a file | Point at the file inside that directory. |
| `Users file … contains no usernames (expected lines starting with '- ')` | File has no parseable bullets | Add one or more `- <username>` lines. |
```

- [ ] **Step 5: Update the `generate_code_review_report` description in `docs/mcp-user-manual.md`**

Replace the description paragraph at line 49 (just under `### `generate_code_review_report``):

```markdown
Generates a code-review report for the configured repositories and users between the given dates. Writes per-user JSON files plus a CSV summary into the archive directory and returns their paths. **Does not return report contents inline** — read the files separately to inspect them.
```

with:

```markdown
Generates a code-review report for the configured repositories and the users listed in a markdown file between the given dates. Writes per-user JSON files plus a CSV summary into the archive directory and returns their paths. **Does not return report contents inline** — read the files separately to inspect them.
```

- [ ] **Step 6: Add the `usersFile` parameter row in `docs/mcp-user-manual.md`**

In the `### `generate_code_review_report`` section's parameters table (currently `startDate` and `toDate` rows), add a third row:

```markdown
| `usersFile` | string | no       | Path to a markdown file with one `- <username>` bullet per line. Omit or leave blank to fall back to `config/usersBNPL.md`. The override is **review-only**; the Kanban tool ignores it. |
```

- [ ] **Step 7: Replace the "currently hardcoded" sentence in `docs/mcp-user-manual.md`**

Replace the line:

```markdown
The repositories scanned and the users aggregated are currently **hardcoded** in `CodeReviewService.prepareReport(...)`. Edit that file to change them.
```

with:

```markdown
The repositories scanned are currently **hardcoded** in `CodeReviewService.prepareReport(...)`. Edit that file to change them. The users aggregated are read from `config/usersBNPL.md` by default; pass a different `usersFile` argument to override per call.
```

- [ ] **Step 8: Add error rows to `docs/mcp-user-manual.md` Errors section**

In the bullet list under "## Errors" (currently two bullets about date parsing and inverted ranges), append:

```markdown
- `usersFile` points at a missing path, a directory, or a file with no `- <username>` bullets — message names the path and the specific failure.
```

- [ ] **Step 9: Visual sanity check**

Run: `git diff docs/cli-user-manual.md docs/mcp-user-manual.md`
Confirm the additions sit naturally next to the existing sections; no duplicate rows; tables are still properly aligned.

- [ ] **Step 10: Commit**

```bash
git add docs/cli-user-manual.md docs/mcp-user-manual.md
git commit -m "document --usersFile flag and usersFile MCP param"
```

---

## Task 7: Final verification

- [ ] **Step 1: Run the complete build**

Run: `./mvnw clean install`
Expected: BUILD SUCCESS — full compile + all tests + jar package.

- [ ] **Step 2: Sanity-check the staged commits**

Run: `git log --oneline -7`
Expected to see, in order (newest first):
```
... document --usersFile flag and usersFile MCP param
... add --usersFile CLI flag for review reports
... add usersFile param to generate_code_review_report MCP tool
... thread users list through prepareReport via UsersFileLoader
... add UsersFileLoader for parsing markdown user lists
... add config/usersBNPL.md as default code-review users list
```

- [ ] **Step 3: Spot-check the diff against `main` (or your base branch)**

Run: `git diff --stat $(git merge-base HEAD main)..HEAD`
Confirm:
- 3 files added: `config/usersBNPL.md`, `UsersFileLoader.java`, `UsersFileLoaderTest.java`.
- 5 production files modified: `CodeReviewService.java`, `CliRunner.java`, `JiraToolboxMcpTools.java`, `CliArguments.java`, `CliArgumentParser.java`.
- 3 test files modified: `CliArgumentParserTest.java`, `CliRunnerTest.java`, `JiraToolboxMcpToolsTest.java`.
- 2 docs modified: `docs/cli-user-manual.md`, `docs/mcp-user-manual.md`.

If any expected file is missing or unexpected files appear, investigate before considering the plan complete.

- [ ] **Step 4: Done**

The work is complete. The default file lives at `config/usersBNPL.md`; CLI users can override with `--usersFile`/`-u`; MCP clients can override with the optional `usersFile` parameter; the existing analyzing-code-review-report skill is unaffected (the per-user file naming has not changed).
