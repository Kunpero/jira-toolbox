# Code-Review Users File — Design

**Date:** 2026-05-03
**Status:** Approved (pending implementation plan)

## Problem

`CodeReviewService.prepareReport` currently hardcodes the BNPL team user list (`src/main/java/org/example/jiratoolbox/service/CodeReviewService.java:49`):

```java
List<String> users = List.of("kulich", "pantileev", "Rakhimbaev",
        "e.osokin", "v.niiazov", "a.podushko", "ai.jira");
```

Editing the list requires a code change and rebuild. We want the list to live in a markdown file the team can edit directly, and we want CLI/MCP callers to be able to point the report generator at a different users file when needed (other teams, ad-hoc runs, etc.).

## Scope

**In scope**
- Move the hardcoded user list out of `CodeReviewService` into a markdown file at `config/usersBNPL.md`.
- Add a CLI flag `--usersFile` / `-u` (REVIEW only) and an MCP tool parameter `usersFile` (optional) that point at the file.
- Default fallback: when no flag/param is passed, the CLI and MCP tool both read `config/usersBNPL.md` from the configured path.
- Update the `generate_code_review_report` MCP `@Tool` description so the agent knows about the new parameter and the file format.
- Update `docs/cli-user-manual.md` and `docs/mcp-user-manual.md`.

**Out of scope**
- The hardcoded repositories list (`CodeReviewService.java:45-47`). Same pattern applies but explicitly deferred to a follow-up.
- A new project-local skill for "generating a code-review report". The MCP `@Tool` description is the single source of truth the agent reads; a separate skill would be redundant.
- Bundling the default file inside the jar (`src/main/resources/`). Keeping it on the filesystem at `config/usersBNPL.md` is what allows humans to edit it without recompiling — that is the whole point of this change.
- Validating username shape, deduplicating entries, or enforcing the file extension.

## Decisions

| Decision | Choice | Reason |
|---|---|---|
| File format | Markdown bullet list (`- <username>`) with optional `<!-- ... -->` comments | Reads as proper markdown; trivial 5-line parser; affords inline annotations like "ai.jira = bot" |
| Default file location | `config/usersBNPL.md` (repo-tracked, working-directory relative) | Mirrors the existing `archive/` convention; humans can edit via PR |
| CLI flag | `--usersFile` / `-u`, optional, REVIEW only | Matches existing flag convention (`--type/-t`, `--startDate/-s` …); `--excludeLabels` is the precedent for "REVIEW or KANBAN only" rejection |
| MCP parameter | `usersFile` (`@ToolParam(required = false)`) | Optional with default fallback keeps existing callers working unchanged |
| Loader location | New `service/UsersFileLoader` `@Component` | Keeps `CodeReviewService` focused on aggregation; parser is independently unit-testable |
| Default path source | `@Value("${jiraToolbox.usersFile:config/usersBNPL.md}")` injected into `UsersFileLoader`'s constructor | Mirrors `ArchivePathResolver` exactly — same prefix (`jiraToolbox.*`), same in-annotation default. `JiraProperties` is reserved for `jira.*` credentials and is not the right home. |
| Skill update target | MCP `@Tool` description (not a new project skill) | Single source of truth for the agent; no separate "generation" skill exists today and one would be redundant |

## Architecture

```
┌────────────────────┐                ┌────────────────────┐
│  CliArgumentParser │                │ JiraToolboxMcpTools│
│  parses --usersFile│                │  @ToolParam        │
└──────────┬─────────┘                │  usersFile         │
           │                          └──────────┬─────────┘
           │ Path or null                        │ String or null
           ▼                                     ▼
       ┌──────────────────────────────────────────────┐
       │              UsersFileLoader                 │
       │  - resolves effective path (arg or default)  │
       │  - reads markdown, extracts bullet usernames │
       │  - returns List<String>                      │
       └──────────────────────┬───────────────────────┘
                              │ List<String>
                              ▼
                  ┌──────────────────────────┐
                  │   CodeReviewService      │
                  │   prepareReport(         │
                  │     start, end,          │
                  │     users: List<String>) │
                  └──────────────────────────┘
```

`UsersFileLoader` is the only component that knows the file format and the default-path fallback. Both entry points call it with their entry-specific `Path` (or null) and pass the resulting `List<String>` to the service. `CodeReviewService` becomes content-agnostic and gains no new I/O concern.

## Components

### New: `service/UsersFileLoader.java`

Spring `@Component` (unconditional, present under both `cli` and `mcp` profiles). Default path comes from `@Value("${jiraToolbox.usersFile:config/usersBNPL.md}")` injected via the constructor — same pattern as `ArchivePathResolver`. No change to `JiraProperties` or `application.properties` is required (the default is baked into the annotation).

```java
@Component
public class UsersFileLoader {
    private final Path defaultPath;

    public UsersFileLoader(@Value("${jiraToolbox.usersFile:config/usersBNPL.md}") String defaultPath) {
        this.defaultPath = Path.of(defaultPath);
    }

    public List<String> load(Path explicitPath) {
        Path path = (explicitPath != null) ? explicitPath : defaultPath;
        // read file → extract usernames from `- <name>` bullets → return List<String>
    }
}
```

Parser rules:
- Read all lines.
- For each line: trim leading/trailing whitespace.
- If the line starts with `- `, drop the dash, then drop everything from the first `<!--` to the end of the line (HTML-style comment stripping — trailing or otherwise), trim again, keep the result if non-empty.
- Skip everything else (headings, blank lines, prose).
- Preserve order. No deduplication (the file is human-curated; downstream filtering already de-dupes via `Set`).

### New: `config/usersBNPL.md`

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

### Modified: `service/CodeReviewService`

- New signature: `prepareReport(LocalDate startDate, LocalDate toDate, List<String> users)`.
- Delete the hardcoded list on line 49.
- Keep the repositories list on lines 45-47 unchanged (out of scope).
- Defensive validation: throw `IllegalArgumentException("users must not be empty")` if the parameter is null or empty.

### Modified: `cli/CliArguments`

```java
public record CliArguments(
        ExecutionType type,
        LocalDate startDate,
        LocalDate toDate,
        String excludeLabels,
        Path usersFile          // nullable
) {}
```

### Modified: `cli/CliArgumentParser`

- Add `--usersFile` / `-u` to `isSupportedKey` and `normalizeKey`.
- After the existing `--excludeLabels` REVIEW/KANBAN check, add the symmetric one: reject `--usersFile` for KANBAN (`"--usersFile is only supported for review"`).
- Resolve the value with `Path.of(value)` if present; otherwise leave the field null.
- Update `usage()` to document the new flag.

### Modified: `cli/CliRunner`

- Inject `UsersFileLoader`.
- REVIEW branch: `List<String> users = usersFileLoader.load(cli.usersFile()); codeReviewService.prepareReport(start, end, users);`.
- KANBAN branch unchanged.

### Modified: `mcp/JiraToolboxMcpTools.generateCodeReviewReport`

- Inject `UsersFileLoader`.
- Add `@ToolParam(required = false, description = "...") String usersFile` parameter.
- Resolve `Path path = (usersFile == null || usersFile.isBlank()) ? null : Path.of(usersFile);`
- `List<String> users = usersFileLoader.load(path); codeReviewService.prepareReport(start, end, users);`
- Update the `@Tool(description = ...)` to mention the new parameter, the markdown bullet format (`"- <username>"`), and that omitting it falls back to the configured default file.
- `ReportResult` is **not** extended in this iteration (deferred; not load-bearing now).

### Modified: `docs/cli-user-manual.md` and `docs/mcp-user-manual.md`

Document the new flag/parameter, the markdown format, the default fallback, and the REVIEW-only constraint.

## Data flow

### CLI (`./mvnw spring-boot:run -Dspring-boot.run.arguments="--type review --startDate ... --toDate ... --usersFile config/usersBNPL.md"`)

1. Spring boots with `cli` profile → `CliRunner.run(args)`.
2. `CliArgumentParser.parse` validates and stores `Path.of(value)` in `CliArguments.usersFile` (or null if omitted).
3. `CliRunner` REVIEW branch calls `usersFileLoader.load(cli.usersFile())`.
   - Non-null path → use as-is.
   - Null path → fall back to `Path.of(properties.getUsersFile())` → `config/usersBNPL.md`.
4. Loader reads file, parses bullets, returns `List<String>`.
5. `codeReviewService.prepareReport(start, end, users)`.

### MCP (`generate_code_review_report(startDate, toDate, usersFile?)`)

1. Spring AI dispatches to `generateCodeReviewReport`.
2. Date parsing + range check (unchanged).
3. `Path path = (usersFile blank) ? null : Path.of(usersFile);`.
4. `usersFileLoader.load(path)` — same fallback semantics as CLI.
5. `codeReviewService.prepareReport(start, end, users)` — unchanged thereafter.

### Path resolution semantics

- Absolute user-supplied path → honored as-is.
- Relative user-supplied path → resolved against the JVM's working directory.
- Default `config/usersBNPL.md` → also working-directory relative. In the MCP profile, the working directory is set by the MCP client launching the jar; `configuring-jira-toolbox-mcp` already documents using the project root as `cwd`.

## Error handling

| # | Failure | Where caught | Exception | Message |
|---|---|---|---|---|
| 1 | `--usersFile` passed with `--type kanban` | `CliArgumentParser` | `CliParsingException` | `"--usersFile is only supported for review"` |
| 2 | File path doesn't exist | `UsersFileLoader.load` | `IllegalArgumentException` | `"Users file not found: <path>"` |
| 3 | Path exists but is a directory | `UsersFileLoader.load` | `IllegalArgumentException` | `"Users file path is a directory: <path>"` |
| 4 | File unreadable (permissions / I/O) | `UsersFileLoader.load` | `IllegalStateException` wrapping `IOException` | `"Failed to read users file <path>: <cause>"` |
| 5 | File parsed but yields zero usernames | `UsersFileLoader.load` | `IllegalArgumentException` | `"Users file <path> contains no usernames (expected lines starting with '- '). Add at least one entry."` |
| 6 | `prepareReport(users=null or empty)` (defensive) | `CodeReviewService` | `IllegalArgumentException` | `"users must not be empty"` |

Errors propagate up to the entry point. The MCP framework surfaces them as tool errors; the CLI's existing Spring Boot error path logs and exits.

**Not validated**
- Username format / shape (free-form Bitbucket logins).
- Duplicate usernames (downstream `Set` already de-dupes for matching).
- File extension.

If the default `config/usersBNPL.md` is missing and no flag is passed, case #2 fires. That is the intended behavior — silently producing an empty report would be worse.

## Testing

### New: `UsersFileLoaderTest` (`@ExtendWith(MockitoExtension.class)` + JUnit `@TempDir`)

- `load_returnsBulletUsernames` — mixed content (heading, paragraph, bullets, blanks); assert only `- <name>` lines come back, in order.
- `load_stripsTrailingHtmlComment` — `- ai.jira  <!-- bot -->` → `ai.jira`.
- `load_fallsBackToConfiguredDefault_whenPathIsNull` — null arg → reads the constructor-injected default path. Construct the loader directly in the test with a tmp-file path (no Spring context needed).
- `load_throws_whenPathDoesNotExist`
- `load_throws_whenPathIsDirectory`
- `load_throws_whenNoBulletsFound` — file contains only headings/paragraphs.
- `load_throws_whenFileEmpty`
- `load_resolvesAbsolutePath` and `load_resolvesRelativePathAgainstCwd`.

### Modified: `CliArgumentParserTest`

- `parse_acceptsUsersFileForReview` — long form and `-u` short form.
- `parse_rejectsUsersFileForKanban` — symmetric to existing `--excludeLabels` rejection.
- `parse_returnsNullUsersFile_whenFlagOmitted`.
- Update existing assertions that compare against the `CliArguments` record to include the new field.
- Update the `usage()` assertion (if any) to reflect the new flag.

### Modified: `CliRunnerTest`

- Inject mock `UsersFileLoader`.
- REVIEW + no flag → loader called with `null`; returned list passed to `prepareReport`.
- REVIEW + explicit path → loader called with that `Path`.
- KANBAN → loader never invoked.

### Modified: `JiraToolboxMcpToolsTest`

- `generateCodeReviewReport_passesNullPath_whenUsersFileBlank` — empty string and null both → `null` to the loader.
- `generateCodeReviewReport_passesExplicitPath_whenUsersFileProvided`.
- Existing date-range / inverted-range tests unchanged.

### Existing tests to keep green

- `CliProfileSmokeTest`, `McpProfileSmokeTest` — `UsersFileLoader` is unconditional `@Component`, present in both profiles.
- `McpStdoutHygieneTest` — loader uses `log.*`, no `System.out`. Unaffected.

### Not tested

- The `config/usersBNPL.md` content itself — it is data, not code. The "no usernames found" error catches a broken file at runtime.
- Network behavior — unchanged by this work.

## File summary

**New (3)**
- `src/main/java/org/example/jiratoolbox/service/UsersFileLoader.java`
- `config/usersBNPL.md`
- `src/test/java/org/example/jiratoolbox/service/UsersFileLoaderTest.java`

**Modified — production**
- `src/main/java/org/example/jiratoolbox/service/CodeReviewService.java`
- `src/main/java/org/example/jiratoolbox/cli/CliArguments.java`
- `src/main/java/org/example/jiratoolbox/cli/CliArgumentParser.java`
- `src/main/java/org/example/jiratoolbox/cli/CliRunner.java`
- `src/main/java/org/example/jiratoolbox/mcp/JiraToolboxMcpTools.java`

**Modified — docs**
- `docs/cli-user-manual.md`
- `docs/mcp-user-manual.md`

**Modified — tests** (see **Testing** for details)
- `src/test/java/org/example/jiratoolbox/cli/CliArgumentParserTest.java`
- `src/test/java/org/example/jiratoolbox/cli/CliRunnerTest.java`
- `src/test/java/org/example/jiratoolbox/mcp/JiraToolboxMcpToolsTest.java`
