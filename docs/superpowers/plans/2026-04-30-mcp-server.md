# MCP Server for jira-toolbox — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Wrap the existing Spring Boot CLI with an MCP stdio server so an MCP client (Claude Desktop, Claude Code, etc.) can trigger the existing Kanban and Code-Review report generations and receive the resulting file paths. The CLI flow stays fully supported under a default Spring profile.

**Architecture:** Add an `mcp` Spring profile that enables `spring-ai-starter-mcp-server` over stdio and registers a single `@Component` (`JiraToolboxMcpTools`) exposing two `@Tool` methods that delegate to the existing `CodeReviewService` and `KanbanDataService`. The CLI runner moves into a profile-gated bean so the two profiles never both load. Service methods that produce files start returning the list of paths written so the MCP tool result can include them.

**Tech Stack:** Spring Boot 3.5.3, Java 17, Spring AI MCP Server Starter (stdio transport), JUnit 5, Mockito, AssertJ. No LLM dependency.

**Spec:** [docs/superpowers/specs/2026-04-29-mcp-server-design.md](../specs/2026-04-29-mcp-server-design.md).

---

## File Map

**New source files:**
- `src/main/java/org/example/jiratoolbox/cli/CliRunner.java` — owns the body of today's `JiraToolboxApplication.run(...)`, gated by `@Profile("cli")`.
- `src/main/java/org/example/jiratoolbox/service/KanbanDefaults.java` — public constant for `BASE_FILTER`.
- `src/main/java/org/example/jiratoolbox/path/ArchivePathResolver.java` — single source of truth for the configurable `jiraToolbox.archiveDir`. Builds the kanban filename and exposes the archive base directory for the code-review writer.
- `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java` — `@Component @Profile("mcp")` exposing two `@Tool` methods.
- `src/main/java/org/example/jiratoolbox/mcp/ReportResult.java` — Java record returned by both tool methods.
- `src/main/resources/application-mcp.properties` — Spring AI MCP server settings; loaded only when `mcp` profile is active.
- `src/main/resources/logback-spring.xml` — profile-aware appenders (under `mcp` everything goes to stderr).

**Modified source files:**
- `pom.xml` — add Spring AI BOM + `spring-ai-starter-mcp-server` starter.
- `src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java` — drops `implements CommandLineRunner`; loses `run(...)` and the constructor with services. Becomes a plain `@SpringBootApplication` main.
- `src/main/java/org/example/jiratoolbox/config/CoreConfig.java` — add a `Clock` bean so writer/resolver share one source of time.
- `src/main/java/org/example/jiratoolbox/service/CodeReviewReportWriter.java` — Spring constructor now takes `ArchivePathResolver` and `Clock`; `write(...)` returns `List<Path>`. Package-private `(Path, Clock)` constructor stays for tests.
- `src/main/java/org/example/jiratoolbox/service/CodeReviewService.java` — `prepareReport(...)` returns `List<Path>`.
- `src/main/java/org/example/jiratoolbox/service/KanbanDataService.java` — `getProjectData(...)` returns `List<Path>`.
- `src/main/resources/application.properties` — `spring.profiles.default=cli` and `jiraToolbox.archiveDir=archive`.

**New test files:**
- `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java` — replaces `JiraToolboxApplicationTest`. Same routing assertions, against the new bean.
- `src/test/java/org/example/jiratoolbox/path/ArchivePathResolverTest.java` — unit test for the resolver.
- `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java` — unit test, mocked services.
- `src/test/java/org/example/jiratoolbox/mcp/ReportResultTest.java` — Jackson serialization spot-check (the record includes `extraJql:null` for code-review results).
- `src/test/java/org/example/jiratoolbox/cli/CliProfileSmokeTest.java` — `ApplicationContextRunner` with profile `cli`.
- `src/test/java/org/example/jiratoolbox/mcp/McpProfileSmokeTest.java` — `ApplicationContextRunner` with profile `mcp`.
- `src/test/java/org/example/jiratoolbox/mcp/McpStdoutHygieneTest.java` — file-system scan; fails if any source under `src/main/java` references `System.out`.

**Deleted test files:**
- `src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java` — replaced by `CliRunnerTest`.

**Modified test files:**
- `src/test/java/org/example/jiratoolbox/service/CodeReviewReportWriterTest.java` — minor tweak: assert that `write(...)` returns the file paths it produced (the existing assertions about file contents stay).

---

## Notes for the Engineer

**Output path normalization (this is a behavior change for CLI users).** Today, kanban runs write to `./jira_data_<ts>.json` at the project root, and code-review runs write to `./codeReviewResults/<ts>/code_review_*.{json,csv}`. After this change, both write under `./archive/`:
- Kanban: `./archive/jira_data_<ts>.json`.
- Code review: `./archive/<ts>/code_review_*.{json,csv}`.

The default `jiraToolbox.archiveDir=archive` produces this layout. CLI users who want the old layout can set the property to `.` or any other directory.

**Stdio hygiene.** Under the `mcp` profile, **stdout is reserved for MCP JSON-RPC frames**. All logs go to stderr. The `McpStdoutHygieneTest` scans source files and fails on any `System.out` reference under `src/main/java`. Don't bypass it; fix the source.

**Spring AI version.** The plan pins Spring AI BOM `1.0.0`. If `./mvnw clean install` fails with a Spring Boot ↔ Spring AI compatibility error, bump the BOM to the latest 1.0.x and re-run. Don't pull in any Spring AI starter other than `spring-ai-starter-mcp-server` — we don't need an LLM or a web transport.

**Existing test pattern.** This codebase uses `ApplicationContextRunner` for Spring context tests rather than `@SpringBootTest`. Follow that pattern for the smoke tests — see `src/test/java/org/example/jiratoolbox/config/CoreConfigTest.java` for the established style.

---

## Task 1: Add Spring AI MCP server dependency to pom.xml

**Files:**
- Modify: `pom.xml`

- [ ] **Step 1: Add the Spring AI BOM and the MCP server starter**

In `pom.xml`, add a `<dependencyManagement>` block (the project doesn't have one yet) and one new `<dependency>`. Insert the BOM block above the existing `<dependencies>` block, and add the starter inside the existing `<dependencies>` block.

Add above `<dependencies>`:

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.springframework.ai</groupId>
            <artifactId>spring-ai-bom</artifactId>
            <version>1.0.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>
```

Add inside `<dependencies>` (placement order doesn't matter; group it next to the other Spring starters):

```xml
<dependency>
    <groupId>org.springframework.ai</groupId>
    <artifactId>spring-ai-starter-mcp-server</artifactId>
</dependency>
```

- [ ] **Step 2: Verify the build resolves the new dependency**

Run: `./mvnw clean test`
Expected: BUILD SUCCESS. All existing tests pass. The new starter is on the classpath but no code uses it yet.

If you get a Spring Boot ↔ Spring AI compatibility error, try the latest Spring AI 1.0.x BOM and rerun. Do **not** pull in `spring-ai-starter-mcp-server-webmvc` or any other transport — stdio only.

- [ ] **Step 3: Commit**

```bash
git add pom.xml
git commit -m "add spring-ai-starter-mcp-server dependency"
```

---

## Task 2: Add a `Clock` bean

**Why now:** The new `ArchivePathResolver` and the existing `CodeReviewReportWriter` both need a `Clock`. Centralizing it in `CoreConfig` keeps tests simple — they can override one bean to fix time.

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/config/CoreConfig.java`

- [ ] **Step 1: Add a Clock bean to `CoreConfig`**

Append the bean inside the existing `CoreConfig` class. Keep imports minimal.

```java
@Bean
public Clock clock() {
    return Clock.systemDefaultZone();
}
```

Add the import: `import java.time.Clock;`.

- [ ] **Step 2: Run the test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS — no behavior change yet, the bean is unused.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/config/CoreConfig.java
git commit -m "add Clock bean for shared time source"
```

---

## Task 3: Move `BASE_KANBAN_FILTER` into `service/KanbanDefaults`

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/service/KanbanDefaults.java`
- Modify: `src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java` — remove the private constant, reference `KanbanDefaults.BASE_FILTER`.
- Modify: `src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java` — replace the duplicated string with `KanbanDefaults.BASE_FILTER`.

- [ ] **Step 1: Create `KanbanDefaults`**

```java
package org.example.jiratoolbox.service;

public final class KanbanDefaults {

    public static final String BASE_FILTER =
            "(project in (BNPL, DEVSCRED) or (project = UI and component = BNPL))"
                    + " and status in (Tested, Deployed, Closed)";

    private KanbanDefaults() {
    }
}
```

- [ ] **Step 2: Replace the constant reference in `JiraToolboxApplication`**

In `JiraToolboxApplication.java`, delete the private `BASE_KANBAN_FILTER` constant (lines 27–29). Replace its usage in `run(...)`:

```java
String filter = KanbanDefaults.BASE_FILTER;
```

Add the import: `import org.example.jiratoolbox.service.KanbanDefaults;`.

- [ ] **Step 3: Replace the duplicated string in `JiraToolboxApplicationTest`**

In `JiraToolboxApplicationTest.java`, delete the local `BASE_KANBAN_FILTER` constant (lines 26–28) and reference `KanbanDefaults.BASE_FILTER` everywhere it was used.

Add the import: `import org.example.jiratoolbox.service.KanbanDefaults;`. Replace the three usages: `eq(BASE_KANBAN_FILTER)` → `eq(KanbanDefaults.BASE_FILTER)`, and the concatenation in the `--excludeLabels` test → `KanbanDefaults.BASE_FILTER + " and " + exclude`.

- [ ] **Step 4: Run the test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS. All existing tests pass.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/KanbanDefaults.java \
        src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java \
        src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java
git commit -m "extract BASE_KANBAN_FILTER into KanbanDefaults"
```

---

## Task 4: Add `ArchivePathResolver` and the `jiraToolbox.archiveDir` property

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/path/ArchivePathResolver.java`
- Create: `src/test/java/org/example/jiratoolbox/path/ArchivePathResolverTest.java`
- Modify: `src/main/resources/application.properties` — add the property.

- [ ] **Step 1: Write the failing test**

Create `src/test/java/org/example/jiratoolbox/path/ArchivePathResolverTest.java`:

```java
package org.example.jiratoolbox.path;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ArchivePathResolverTest {

    private final Clock fixedClock = Clock.fixed(
            Instant.parse("2026-04-30T09:15:30Z"),
            ZoneOffset.UTC);

    @Test
    void archiveBaseReturnsConfiguredDirectory() {
        ArchivePathResolver resolver = new ArchivePathResolver("custom-archive", fixedClock);

        assertThat(resolver.archiveBase()).isEqualTo(Path.of("custom-archive"));
    }

    @Test
    void kanbanReportPathBuildsTimestampedJsonUnderArchive() {
        ArchivePathResolver resolver = new ArchivePathResolver("archive", fixedClock);

        String path = resolver.kanbanReportPath();

        assertThat(path).isEqualTo(Path.of("archive", "jira_data_2026-04-30_09-15-30.json").toString());
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./mvnw test -Dtest=ArchivePathResolverTest`
Expected: COMPILATION FAILURE — `ArchivePathResolver` does not exist.

- [ ] **Step 3: Create `ArchivePathResolver`**

```java
package org.example.jiratoolbox.path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class ArchivePathResolver {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path archiveBase;
    private final Clock clock;

    public ArchivePathResolver(@Value("${jiraToolbox.archiveDir:archive}") String archiveDir,
                               Clock clock) {
        this.archiveBase = Path.of(archiveDir);
        this.clock = clock;
    }

    public Path archiveBase() {
        return archiveBase;
    }

    public String kanbanReportPath() {
        String stamp = LocalDateTime.now(clock).format(STAMP);
        return archiveBase.resolve("jira_data_" + stamp + ".json").toString();
    }
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./mvnw test -Dtest=ArchivePathResolverTest`
Expected: PASS.

- [ ] **Step 5: Add the property to `application.properties`**

Append to `src/main/resources/application.properties`:

```properties
jiraToolbox.archiveDir=archive
```

- [ ] **Step 6: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/path/ArchivePathResolver.java \
        src/test/java/org/example/jiratoolbox/path/ArchivePathResolverTest.java \
        src/main/resources/application.properties
git commit -m "add ArchivePathResolver and jiraToolbox.archiveDir property"
```

---

## Task 5: Refactor `CodeReviewReportWriter` to use the resolver and return `List<Path>`

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/service/CodeReviewReportWriter.java`
- Modify: `src/test/java/org/example/jiratoolbox/service/CodeReviewReportWriterTest.java`

- [ ] **Step 1: Update the existing tests to expect `List<Path>` from `write(...)`**

In `CodeReviewReportWriterTest.java`, change the four existing tests to capture the return value and assert it contains the files they already verify on disk. For example, in `writesAggregateJsonInTimestampedRunDirectory`:

```java
@Test
void writesAggregateJsonInTimestampedRunDirectory() throws IOException {
    CodeReviewReportWriter writer = new CodeReviewReportWriter(baseDir, fixedClock);
    PullRequestData kulichPr = new PullRequestData().setTitle("Add feature X").setReviewedCount(1);
    Map<String, List<PullRequestData>> report = Map.of("kulich", List.of(kulichPr));

    List<Path> written = writer.write(report);

    Path runDir = baseDir.resolve("2026-04-17_14-30-00");
    Path aggregateJson = runDir.resolve("code_review_2026-04-17_14-30-00.json");
    Path aggregateCsv = runDir.resolve("code_review_2026-04-17_14-30-00.csv");
    Path perUser = runDir.resolve("code_review_kulich.json");
    assertThat(written).containsExactlyInAnyOrder(aggregateJson, aggregateCsv, perUser);

    // ...existing on-disk assertions stay...
}
```

Apply the same change to the other three tests:
- `writesAggregateCsvWithPerUserRows` — assert returned list contains the aggregate JSON, the CSV, and one per-user JSON for each map key.
- `writesOnePerUserJsonWithSingleEntryMap` — assert the returned list contains the aggregate JSON, the CSV, and both per-user JSONs.
- `emptyMapWritesOnlyHeaderCsvAndEmptyAggregateJson` — assert the returned list contains exactly the aggregate JSON and the CSV.

Add the import: `import java.util.ArrayList;` is not needed here, but `import java.util.List;` already exists. Add `import java.nio.file.Path;` if not already imported (it is).

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./mvnw test -Dtest=CodeReviewReportWriterTest`
Expected: COMPILATION FAILURE — `write(...)` returns `void`, not `List<Path>`.

- [ ] **Step 3: Update `CodeReviewReportWriter`**

Change the production `write` method to track files and return them, and replace the no-arg constructor with one that takes the resolver.

```java
package org.example.jiratoolbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.dto.PullRequestData;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@Slf4j
@Service
public class CodeReviewReportWriter {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path baseDir;
    private final Clock clock;
    private final ObjectMapper mapper;

    public CodeReviewReportWriter(ArchivePathResolver archivePaths, Clock clock) {
        this(archivePaths.archiveBase(), clock);
    }

    CodeReviewReportWriter(Path baseDir, Clock clock) {
        this.baseDir = baseDir;
        this.clock = clock;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    public List<Path> write(Map<String, List<PullRequestData>> reportData) throws IOException {
        String timestamp = LocalDateTime.now(clock).format(TIMESTAMP);
        Path runDir = baseDir.resolve(timestamp);
        Files.createDirectories(runDir);

        List<Path> written = new ArrayList<>();

        Path aggregateJson = runDir.resolve("code_review_" + timestamp + ".json");
        writeJson(aggregateJson, reportData);
        written.add(aggregateJson);
        log.info("Wrote code review report to {}", aggregateJson.toAbsolutePath());

        Path aggregateCsv = runDir.resolve("code_review_" + timestamp + ".csv");
        Files.writeString(aggregateCsv, renderCsv(reportData), StandardCharsets.UTF_8);
        written.add(aggregateCsv);
        log.info("Wrote code review CSV to {}", aggregateCsv.toAbsolutePath());

        for (Map.Entry<String, List<PullRequestData>> entry : reportData.entrySet()) {
            Path perUser = runDir.resolve("code_review_" + entry.getKey() + ".json");
            writeJson(perUser, Map.of(entry.getKey(), entry.getValue()));
            written.add(perUser);
            log.info("Wrote per-user code review report to {}", perUser.toAbsolutePath());
        }

        return written;
    }

    private String renderCsv(Map<String, List<PullRequestData>> reportData) {
        StringBuilder csv = new StringBuilder();
        csv.append("username,pullRequestCount,reviewedCount,approvedCount,commentsCount\n");
        for (Entry<String, List<PullRequestData>> entry : reportData.entrySet()) {
            List<PullRequestData> prs = entry.getValue();
            int pullRequestCount = prs.size();
            int reviewedCount = prs.stream().mapToInt(PullRequestData::getReviewedCount).sum();
            int approvedCount = prs.stream().mapToInt(PullRequestData::getApprovedCount).sum();
            int commentsCount = prs.stream().mapToInt(pr -> pr.getComments().size()).sum();
            csv.append(entry.getKey())
                    .append(",").append(pullRequestCount)
                    .append(",").append(reviewedCount)
                    .append(",").append(approvedCount)
                    .append(",").append(commentsCount)
                    .append("\n");
        }
        return csv.toString();
    }

    private void writeJson(Path path, Object value) throws IOException {
        Files.writeString(path, mapper.writeValueAsString(value), StandardCharsets.UTF_8);
    }
}
```

Two important notes:
- The old no-arg constructor (which hardcoded `Path.of("codeReviewResults")`) is **gone**. The Spring constructor now takes `ArchivePathResolver` + `Clock`. Spring DI will inject both.
- The package-private `(Path, Clock)` constructor is unchanged so the existing tests still work.
- The `DEFAULT_BASE_DIR` constant is removed — no longer used.

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./mvnw test -Dtest=CodeReviewReportWriterTest`
Expected: PASS — all four tests now assert the returned list and contents on disk.

- [ ] **Step 5: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS. The application still hasn't changed externally.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/CodeReviewReportWriter.java \
        src/test/java/org/example/jiratoolbox/service/CodeReviewReportWriterTest.java
git commit -m "writer returns paths and reads archive base from ArchivePathResolver"
```

---

## Task 6: `CodeReviewService.prepareReport` returns `List<Path>`

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/service/CodeReviewService.java`

- [ ] **Step 1: Change the method signature and pass through the writer's return**

In `CodeReviewService.java`, change:

```java
public void prepareReport(LocalDate startDate, LocalDate toDate) throws IOException {
    // ...
    reportWriter.write(map);
}
```

to:

```java
public List<Path> prepareReport(LocalDate startDate, LocalDate toDate) throws IOException {
    // ...
    return reportWriter.write(map);
}
```

Add the import: `import java.nio.file.Path;`. The `List` import already exists.

- [ ] **Step 2: Run the test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS — `JiraToolboxApplication.run(...)` already discards the return value (it just calls the method), so no caller breaks.

- [ ] **Step 3: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/CodeReviewService.java
git commit -m "CodeReviewService.prepareReport returns written paths"
```

---

## Task 7: `KanbanDataService.getProjectData` returns `List<Path>`

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/service/KanbanDataService.java`

- [ ] **Step 1: Change the method signature**

In `KanbanDataService.java`, change `void getProjectData(...)` to `List<Path> getProjectData(...)`. Replace the early return inside the empty-transitions branch with `return List.of();` (today the method falls out via `return;` and writes nothing in that case — preserve that behavior). Inside the file-write branch, return a singleton list of the path; otherwise return an empty list.

The full updated method body:

```java
@SneakyThrows
public List<Path> getProjectData(LocalDate fromDate, LocalDate toDate, String jsonFilePath, String filter) {
    JiraSearchResponse testedIssuesOnStartDate = remoteJiraService.search(fromDate, toDate, filter);
    Map<String, Object> root = new HashMap<>();
    List<Map<String, Object>> issuesArray = new ArrayList<>();

    for (JiraIssue issue : testedIssuesOnStartDate.getIssues()) {
        List<StatusTransition> transitions = extractStatusChanges(issue.getChangelog());
        if (transitions.isEmpty()) {
            log.warn("No status transitions found for issue: {}", issue.getKey());
            return List.of();
        }

        transitions.sort(Comparator.comparing(StatusTransition::getTimestamp));
        issuesArray.add(buildIssueTransitionsJson(issue));
    }
    root.put("issues", issuesArray);
    ObjectMapper mapper = new ObjectMapper();
    String json = mapper.writeValueAsString(root);
    if (jsonFilePath != null && !jsonFilePath.isBlank()) {
        Path path = Path.of(jsonFilePath);
        if (path.getParent() != null) {
            Files.createDirectories(path.getParent());
        }
        Files.writeString(path, json, StandardCharsets.UTF_8);
        log.info("Wrote issue transitions JSON to {}", path.toAbsolutePath());
        return List.of(path);
    }
    return List.of();
}
```

- [ ] **Step 2: Update the existing test to use the new return type**

In `JiraToolboxApplicationTest.java`, the mocks just `verify(...)`-style — they don't assert the return value. The mock will return `null` by default for any non-stubbed call to `getProjectData`. That works because the production caller in `JiraToolboxApplication.run(...)` ignores the return.

No test changes needed in this task.

- [ ] **Step 3: Run the test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/service/KanbanDataService.java
git commit -m "KanbanDataService.getProjectData returns written paths"
```

---

## Task 8: Wire CLI runner via `ArchivePathResolver` (kanban output moves to archive/)

**Files:**
- Modify: `src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java`
- Modify: `src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java`

**Why:** Today the CLI builds the kanban path with `JsonUtil.getJsonFilePath()`, which returns a bare filename (writes land at the project root). After this task, the path comes from `ArchivePathResolver.kanbanReportPath()`, which puts the file under `archive/` by default.

- [ ] **Step 1: Add `ArchivePathResolver` to the constructor and use it for the kanban path**

In `JiraToolboxApplication.java`, change the field set, constructor (Lombok generates from `@RequiredArgsConstructor`), and `run(...)` body to use the resolver.

```java
private final KanbanDataService kanbanDataService;
private final CodeReviewService codeReviewService;
private final ArchivePathResolver archivePaths;
```

Replace the kanban call in `run(...)`:

```java
kanbanDataService.getProjectData(cli.startDate(), cli.toDate(), archivePaths.kanbanReportPath(), filter);
```

Add import: `import org.example.jiratoolbox.path.ArchivePathResolver;`.

Remove the now-unused import `import static org.example.jiratoolbox.utils.JsonUtil.getJsonFilePath;`.

- [ ] **Step 2: Update the existing test constructor calls**

In `JiraToolboxApplicationTest.java`, every test creates `new JiraToolboxApplication(kanbanDataService, codeReviewService)`. Change to pass a third arg, an `ArchivePathResolver` mock. Add the field declaration:

```java
@Mock
private ArchivePathResolver archivePaths;
```

Update the three constructions to pass `archivePaths`. In the two kanban tests, stub the path to make assertions stable:

```java
when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_test.json");
```

and update the existing `anyString()` matcher in those two tests to `eq("archive/jira_data_test.json")`.

Add import: `import org.example.jiratoolbox.path.ArchivePathResolver;`.

- [ ] **Step 3: Run the tests**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java \
        src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java
git commit -m "kanban CLI uses ArchivePathResolver for output path"
```

---

## Task 9: Extract `CliRunner` and gate it behind `@Profile("cli")`

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/cli/CliRunner.java`
- Create: `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java`
- Modify: `src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java`
- Modify: `src/main/resources/application.properties`
- Delete: `src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java`

- [ ] **Step 1: Create `CliRunner` with the body from `JiraToolboxApplication.run(...)`**

```java
package org.example.jiratoolbox.cli;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.format.DateTimeFormatter;

@Component
@Profile("cli")
@RequiredArgsConstructor
@Slf4j
public class CliRunner implements CommandLineRunner {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final KanbanDataService kanbanDataService;
    private final CodeReviewService codeReviewService;
    private final ArchivePathResolver archivePaths;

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
            codeReviewService.prepareReport(cli.startDate(), cli.toDate());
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

- [ ] **Step 2: Strip `JiraToolboxApplication` back to a plain main**

Replace the contents of `JiraToolboxApplication.java` with:

```java
package org.example.jiratoolbox;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class JiraToolboxApplication {

    public static void main(String[] args) {
        SpringApplication.run(JiraToolboxApplication.class, args);
    }
}
```

- [ ] **Step 3: Add `spring.profiles.default=cli` to `application.properties`**

Append at the top (under `spring.application.name`) of `src/main/resources/application.properties`:

```properties
spring.profiles.default=cli
```

- [ ] **Step 4: Migrate `JiraToolboxApplicationTest` to `CliRunnerTest`**

Delete `src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java`. Create `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java` with the same four tests, retargeted at `CliRunner`:

```java
package org.example.jiratoolbox.cli;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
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

    @Test
    void reviewRoutesToCodeReviewService() throws IOException {
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths);

        runner.run(
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03");

        verify(codeReviewService).prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3));
        verifyNoInteractions(kanbanDataService);
    }

    @Test
    void kanbanWithoutExcludeLabelsUsesBaseFilterOnly() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths);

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
    }

    @Test
    void kanbanWithExcludeLabelsAppendsToFilter() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths);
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
    }

    @Test
    void printsUsageAndStopsOnInvalidInput() {
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths);
        ByteArrayOutputStream errCapture = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        System.setErr(new PrintStream(errCapture));
        try {
            assertThatThrownBy(() -> runner.run(
                    "--type", "review",
                    "--startDate", "bad-date",
                    "--toDate", "2026-03-03"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasCauseInstanceOf(CliParsingException.class);
        } finally {
            System.setErr(originalErr);
        }

        String stderr = errCapture.toString();
        assertThat(stderr).contains("Invalid date for --startDate");
        assertThat(stderr).contains("Usage:");
        verifyNoInteractions(kanbanDataService, codeReviewService);
    }
}
```

- [ ] **Step 5: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS. `CliRunnerTest` runs the same four assertions the deleted test did.

- [ ] **Step 6: Manual smoke check of the CLI flow (optional but recommended)**

If you can run a build, do `./mvnw clean install -DskipTests` and verify the JAR still launches under the default profile:

```
java -jar target/jira-toolbox-0.0.1-SNAPSHOT.jar --type review --startDate 2025-10-01 --toDate 2025-10-01
```

(The run will likely fail with a Bitbucket auth error — that's fine. We're only verifying that `CliRunner` activates and `JiraToolboxMcpTools` does not.)

- [ ] **Step 7: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/JiraToolboxApplication.java \
        src/main/java/org/example/jiratoolbox/cli/CliRunner.java \
        src/main/resources/application.properties \
        src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java
git rm src/test/java/org/example/jiratoolbox/JiraToolboxApplicationTest.java
git commit -m "extract CliRunner gated by cli profile (default)"
```

---

## Task 10: Add `application-mcp.properties` and profile-aware logback config

**Files:**
- Create: `src/main/resources/application-mcp.properties`
- Create: `src/main/resources/logback-spring.xml`

- [ ] **Step 1: Create `application-mcp.properties`**

```properties
spring.ai.mcp.server.name=jira-toolbox
spring.ai.mcp.server.version=0.0.1
spring.ai.mcp.server.stdio=true
spring.ai.mcp.server.type=SYNC
spring.main.banner-mode=off
spring.main.web-application-type=none
```

- [ ] **Step 2: Create `logback-spring.xml`**

```xml
<configuration>
    <springProfile name="mcp">
        <appender name="STDERR" class="ch.qos.logback.core.ConsoleAppender">
            <target>System.err</target>
            <encoder>
                <pattern>%d{HH:mm:ss.SSS} %-5level %logger{36} - %msg%n</pattern>
            </encoder>
        </appender>
        <root level="INFO">
            <appender-ref ref="STDERR"/>
        </root>
    </springProfile>

    <springProfile name="cli">
        <include resource="org/springframework/boot/logging/logback/base.xml"/>
    </springProfile>
</configuration>
```

The CLI profile inherits Spring Boot's default logback config; the MCP profile uses a single STDERR appender so nothing competes with stdout for JSON-RPC frames.

- [ ] **Step 3: Run the test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS — these files are not consumed yet by any tested code path.

- [ ] **Step 4: Commit**

```bash
git add src/main/resources/application-mcp.properties \
        src/main/resources/logback-spring.xml
git commit -m "add MCP profile properties and stderr-only logback"
```

---

## Task 11: Add `mcp/ReportResult` record

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/mcp/ReportResult.java`
- Create: `src/test/java/org/example/jiratoolbox/mcp/ReportResultTest.java`

- [ ] **Step 1: Write the failing test**

```java
package org.example.jiratoolbox.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportResultTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void serializesAllFieldsIncludingNullExtraJqlForCodeReview() throws Exception {
        ReportResult result = new ReportResult(
                "code_review",
                "2025-10-01",
                "2026-03-03",
                null,
                List.of("/abs/archive/2026-04-30/code_review_2026-04-30.csv"));

        String json = mapper.writeValueAsString(result);

        assertThat(json).contains("\"reportType\":\"code_review\"");
        assertThat(json).contains("\"startDate\":\"2025-10-01\"");
        assertThat(json).contains("\"toDate\":\"2026-03-03\"");
        assertThat(json).contains("\"extraJql\":null");
        assertThat(json).contains("\"files\":[\"/abs/archive/2026-04-30/code_review_2026-04-30.csv\"]");
    }

    @Test
    void serializesExtraJqlForKanban() throws Exception {
        ReportResult result = new ReportResult(
                "kanban",
                "2025-10-01",
                "2026-03-03",
                "(labels not in (outlier))",
                List.of("/abs/archive/jira_data_2026-04-30.json"));

        String json = mapper.writeValueAsString(result);

        assertThat(json).contains("\"extraJql\":\"(labels not in (outlier))\"");
    }
}
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./mvnw test -Dtest=ReportResultTest`
Expected: COMPILATION FAILURE — `ReportResult` does not exist.

- [ ] **Step 3: Create the record**

```java
package org.example.jiratoolbox.mcp;

import java.util.List;

public record ReportResult(
        String reportType,
        String startDate,
        String toDate,
        String extraJql,
        List<String> files) {
}
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./mvnw test -Dtest=ReportResultTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/mcp/ReportResult.java \
        src/test/java/org/example/jiratoolbox/mcp/ReportResultTest.java
git commit -m "add ReportResult record for MCP tool responses"
```

---

## Task 12: Add `JiraToolboxMcpTools` and its unit tests

**Files:**
- Create: `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`
- Create: `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java`

- [ ] **Step 1: Write the failing tests**

```java
package org.example.jiratoolbox.mcp;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JiraToolboxMcpToolsTest {

    @Mock CodeReviewService codeReviewService;
    @Mock KanbanDataService kanbanDataService;
    @Mock ArchivePathResolver archivePaths;

    JiraToolboxMcpTools tools;

    @BeforeEach
    void setUp() {
        tools = new JiraToolboxMcpTools(codeReviewService, kanbanDataService, archivePaths);
    }

    @Test
    void generateCodeReviewReport_returnsResultWithFilePaths() throws IOException {
        Path written = Path.of("/abs/archive/2026-04-30/code_review_2026-04-30.csv");
        when(codeReviewService.prepareReport(LocalDate.of(2025, 10, 1), LocalDate.of(2026, 3, 3)))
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
    }

    @Test
    void generateCodeReviewReport_rejectsInvalidToDate() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2025-10-01", "bogus"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("bogus");
        verifyNoInteractions(codeReviewService);
    }

    @Test
    void generateCodeReviewReport_rejectsInvertedRange() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2026-03-03", "2025-10-01"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be on or after startDate");
        verifyNoInteractions(codeReviewService);
    }

    @Test
    void generateKanbanReport_appliesBaseFilterWhenExtraJqlMissing() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_2026-04-30.json");
        when(kanbanDataService.getProjectData(any(), any(), any(), eq(KanbanDefaults.BASE_FILTER)))
                .thenReturn(List.of(Path.of("archive/jira_data_2026-04-30.json")));

        ReportResult result = tools.generateKanbanReport("2025-10-01", "2026-03-03", null);

        assertThat(result.reportType()).isEqualTo("kanban");
        assertThat(result.extraJql()).isNull();
        assertThat(result.files()).containsExactly("archive/jira_data_2026-04-30.json");
    }

    @Test
    void generateKanbanReport_appendsExtraJqlWithAnd() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_2026-04-30.json");
        String extra = "(labels not in (outlier))";

        tools.generateKanbanReport("2025-10-01", "2026-03-03", extra);

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq("archive/jira_data_2026-04-30.json"),
                eq(KanbanDefaults.BASE_FILTER + " and " + extra));
    }

    @Test
    void generateKanbanReport_treatsBlankExtraJqlAsNoFilter() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_2026-04-30.json");

        tools.generateKanbanReport("2025-10-01", "2026-03-03", "   ");

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq("archive/jira_data_2026-04-30.json"),
                eq(KanbanDefaults.BASE_FILTER));
    }

    @Test
    void generateKanbanReport_rejectsInvalidStartDate() {
        assertThatThrownBy(() -> tools.generateKanbanReport("nope", "2026-03-03", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("nope");
        verifyNoInteractions(kanbanDataService);
    }

    @Test
    void generateKanbanReport_rejectsInvertedRange() {
        assertThatThrownBy(() -> tools.generateKanbanReport("2026-03-03", "2025-10-01", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be on or after startDate");
        verifyNoInteractions(kanbanDataService);
    }
}
```

- [ ] **Step 2: Run the tests to verify they fail**

Run: `./mvnw test -Dtest=JiraToolboxMcpToolsTest`
Expected: COMPILATION FAILURE — `JiraToolboxMcpTools` does not exist.

- [ ] **Step 3: Create `JiraToolboxMcpTools`**

```java
package org.example.jiratoolbox.mcp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

@Component
@Profile("mcp")
@RequiredArgsConstructor
@Slf4j
public class JiraToolboxMcpTools {

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final CodeReviewService codeReviewService;
    private final KanbanDataService kanbanDataService;
    private final ArchivePathResolver archivePaths;

    @Tool(description = "Generates a code-review report for the configured repositories and users between the given dates. " +
            "Writes per-user JSON files plus a CSV summary into the archive directory and returns their paths. " +
            "Does not return report contents inline — read the files separately to inspect them.")
    public ReportResult generateCodeReviewReport(
            @ToolParam(description = "Start of range (inclusive), ISO yyyy-MM-dd") String startDate,
            @ToolParam(description = "End of range (inclusive), ISO yyyy-MM-dd") String toDate) throws IOException {

        LocalDate start = parseDate("startDate", startDate);
        LocalDate end = parseDate("toDate", toDate);
        requireOrderedRange(start, end);

        List<Path> written = codeReviewService.prepareReport(start, end);

        return new ReportResult(
                "code_review",
                startDate,
                toDate,
                null,
                written.stream().map(Path::toString).toList());
    }

    @Tool(description = "Generates a Kanban flow report (Jira issues with status transitions) for the date range. " +
            "Writes a single JSON file into the archive directory and returns its path. Does not return contents inline.")
    public ReportResult generateKanbanReport(
            @ToolParam(description = "Start of range (inclusive), ISO yyyy-MM-dd") String startDate,
            @ToolParam(description = "End of range (inclusive), ISO yyyy-MM-dd") String toDate,
            @ToolParam(required = false, description = "Optional JQL fragment appended to the base filter with 'and'") String extraJql) throws IOException {

        LocalDate start = parseDate("startDate", startDate);
        LocalDate end = parseDate("toDate", toDate);
        requireOrderedRange(start, end);

        String filter = KanbanDefaults.BASE_FILTER;
        String normalizedExtra = (extraJql == null || extraJql.isBlank()) ? null : extraJql;
        if (normalizedExtra != null) {
            filter = filter + " and " + normalizedExtra;
        }

        String outputPath = archivePaths.kanbanReportPath();
        List<Path> written = kanbanDataService.getProjectData(start, end, outputPath, filter);

        return new ReportResult(
                "kanban",
                startDate,
                toDate,
                normalizedExtra,
                written.stream().map(Path::toString).toList());
    }

    private static LocalDate parseDate(String paramName, String value) {
        try {
            return LocalDate.parse(value, ISO_DATE);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(paramName + " must be ISO yyyy-MM-dd, got: '" + value + "'", ex);
        }
    }

    private static void requireOrderedRange(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("toDate must be on or after startDate");
        }
    }
}
```

- [ ] **Step 4: Run the tests to verify they pass**

Run: `./mvnw test -Dtest=JiraToolboxMcpToolsTest`
Expected: PASS — all nine tests.

- [ ] **Step 5: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java \
        src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java
git commit -m "add JiraToolboxMcpTools with two report tools"
```

---

## Task 13: Add profile smoke tests

**Files:**
- Create: `src/test/java/org/example/jiratoolbox/cli/CliProfileSmokeTest.java`
- Create: `src/test/java/org/example/jiratoolbox/mcp/McpProfileSmokeTest.java`

**Why `@SpringBootTest` here, not `ApplicationContextRunner`:** these tests verify component-scan + `@Profile` behavior across the whole application, which is exactly what `@SpringBootTest` boots. `ApplicationContextRunner` would either need to bypass component scan (defeating the test's purpose) or duplicate the autoconfig manually.

**Required properties (both tests need these to start the context):**
- `jira.username` / `jira.password` — `CoreConfig.restTemplate(...)` requires one of these branches to succeed.
- `bitbucket.base-url` / `bitbucket.token` — `RemoteBitbucketService` injects both via `@Value` with no defaults; the context fails to start if they're missing.
- `spring.ai.mcp.server.stdio=false` (mcp test only) — prevents the Spring AI starter from launching a stdin-reader thread inside the test JVM. If the actual property name differs in the resolved Spring AI version, check `spring-ai-starter-mcp-server`'s autoconfig and use the equivalent disable flag (or set `spring.ai.mcp.server.enabled=false`).

- [ ] **Step 1: Write `CliProfileSmokeTest`**

```java
package org.example.jiratoolbox.cli;

import org.example.jiratoolbox.mcp.JiraToolboxMcpTools;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "jira.username=test",
        "jira.password=test",
        "bitbucket.base-url=http://localhost",
        "bitbucket.token=test"
})
@ActiveProfiles("cli")
class CliProfileSmokeTest {

    @MockitoBean
    RestTemplate restTemplate;

    @Autowired
    ApplicationContext ctx;

    @Test
    void cliProfileRegistersCliRunnerOnly() {
        assertThat(ctx.getBeansOfType(CliRunner.class)).hasSize(1);
        assertThat(ctx.getBeansOfType(JiraToolboxMcpTools.class)).isEmpty();
    }
}
```

- [ ] **Step 2: Write `McpProfileSmokeTest`**

```java
package org.example.jiratoolbox.mcp;

import org.example.jiratoolbox.cli.CliRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "jira.username=test",
        "jira.password=test",
        "bitbucket.base-url=http://localhost",
        "bitbucket.token=test",
        "spring.ai.mcp.server.stdio=false"
})
@ActiveProfiles("mcp")
class McpProfileSmokeTest {

    @MockitoBean
    RestTemplate restTemplate;

    @Autowired
    ApplicationContext ctx;

    @Test
    void mcpProfileRegistersMcpToolsAndOmitsCliRunner() {
        assertThat(ctx.getBeansOfType(JiraToolboxMcpTools.class)).hasSize(1);
        assertThat(ctx.getBeansOfType(CliRunner.class)).isEmpty();
    }
}
```

- [ ] **Step 3: Run the smoke tests**

Run: `./mvnw test -Dtest=CliProfileSmokeTest,McpProfileSmokeTest`
Expected: PASS for both.

If `McpProfileSmokeTest` hangs at JVM shutdown, the Spring AI starter's stdio thread is still active. Confirm `spring.ai.mcp.server.stdio=false` made it into properties; if the property name differs in the resolved Spring AI version, find the right disable flag in the starter's autoconfig and update both this test and `application-mcp.properties` if appropriate (we want stdio enabled in production, disabled only in tests).

- [ ] **Step 4: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 5: Commit**

```bash
git add src/test/java/org/example/jiratoolbox/cli/CliProfileSmokeTest.java \
        src/test/java/org/example/jiratoolbox/mcp/McpProfileSmokeTest.java
git commit -m "add profile smoke tests for cli and mcp"
```

---

## Task 14: Add the stdout-hygiene source-scan test

**Why this test exists:** Under the `mcp` profile, anything written to stdout that isn't a JSON-RPC frame breaks the protocol. A grep-style scan against `src/main/java` is a fast, reliable regression guard against future contributors adding `System.out.println(...)`.

**Files:**
- Create: `src/test/java/org/example/jiratoolbox/mcp/McpStdoutHygieneTest.java`

- [ ] **Step 1: Write the test**

```java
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
```

- [ ] **Step 2: Run the test**

Run: `./mvnw test -Dtest=McpStdoutHygieneTest`
Expected: PASS — the existing codebase uses SLF4J consistently and has no `System.out` references in `src/main/java`.

If the test fails, the failure message will list the offending files. Replace each `System.out.println(...)` with a logger call (`log.info(...)` etc.) at an appropriate level. Do not bypass the check.

- [ ] **Step 3: Run the full test suite**

Run: `./mvnw test`
Expected: BUILD SUCCESS.

- [ ] **Step 4: Commit**

```bash
git add src/test/java/org/example/jiratoolbox/mcp/McpStdoutHygieneTest.java
git commit -m "add source-scan test forbidding System.out under src/main/java"
```

---

## Task 15: End-to-end manual verification

**Why this is manual:** Driving a real MCP client end-to-end against this server is harder to automate than the value it provides. A short manual checklist on the actual artifact catches integration issues the unit and smoke tests cannot.

- [ ] **Step 1: Build the JAR**

Run: `./mvnw clean install`
Expected: BUILD SUCCESS, with `target/jira-toolbox-0.0.1-SNAPSHOT.jar` produced.

- [ ] **Step 2: Verify the CLI flow still works**

```
java -jar target/jira-toolbox-0.0.1-SNAPSHOT.jar --type kanban --startDate 2025-10-01 --toDate 2025-10-01
```

Expected: runs the kanban flow (may fail on remote auth if credentials are blank — that's fine; what matters is that the CLI runner is invoked and no MCP server boots).

- [ ] **Step 3: Configure an MCP client**

Add to your MCP client's `mcpServers` configuration (Claude Desktop / Claude Code):

```json
{
  "mcpServers": {
    "jira-toolbox": {
      "command": "java",
      "args": [
        "-jar", "/absolute/path/to/jira-toolbox-0.0.1-SNAPSHOT.jar",
        "--spring.profiles.active=mcp"
      ]
    }
  }
}
```

- [ ] **Step 4: Verify both tools are visible**

Restart the MCP client. In a session, list available tools. Confirm `generate_code_review_report` and `generate_kanban_report` are listed.

- [ ] **Step 5: Invoke each tool with a small range**

Ask the agent to call `generate_kanban_report` with a one-day range. Verify:
- The tool result is a JSON object with `reportType`, `startDate`, `toDate`, `extraJql`, `files`.
- The `files[0]` path exists on disk under `archive/`.
- Stderr (visible in the MCP client's server log, if it exposes one) shows normal logging; no log lines appear in stdout.

Repeat for `generate_code_review_report`.

- [ ] **Step 6: Notes & sign-off**

If anything in steps 4-5 fails, file a follow-up issue with the exact error and the JAR's `--debug` output. Otherwise, the implementation is done.

No commit for this task — it's verification only.

---

## Out-of-scope (do not do here)

- Move repositories/users out of `CodeReviewService.prepareReport` into properties.
- Granular MCP tools (`fetch_jira_issues`, etc.).
- Archive-list / archive-read MCP tools.
- HTTP/SSE transport.
- The analysis skill that consumes the generated files (separate brainstorm).
