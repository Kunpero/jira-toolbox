# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

A Spring Boot 3.5.3 tool (Java 17) that fetches data from Jira and Bitbucket Server APIs and generates analytics reports. It runs in one of two profiles — no web server, no REST endpoints in either:

- **`cli` profile (default)** — `CliRunner` reads command-line args and dispatches to a single report run, then exits.
- **`mcp` profile** — boots a Spring AI MCP stdio server (`spring-ai-starter-mcp-server`) that exposes the same report flows as MCP tools for an external agent (Claude Desktop, Claude Code, etc.).

Two report types in either profile:
- **KANBAN** — fetches Jira issues with status transition history, outputs JSON for flow metrics / CFD visualization.
- **REVIEW** — fetches Bitbucket pull request activities, outputs per-user code review metrics as JSON + CSV.

All outputs land under `archive/` by default (configurable via `jiraToolbox.archiveDir`).

## Build & Test Commands

```bash
./mvnw clean install              # Build + run all tests
./mvnw test                       # Run tests only
./mvnw spring-boot:run -Dspring-boot.run.arguments="--type review --startDate 2025-10-01 --toDate 2026-03-03"
./mvnw test -Dtest=CliArgumentParserTest              # Run a single test class
./mvnw test -Dtest=CliArgumentParserTest#testMethod    # Run a single test method
```

Run the MCP profile (typically launched as a subprocess by an MCP client):

```bash
java -jar target/jira-toolbox-0.0.1-SNAPSHOT.jar --spring.profiles.active=mcp
```

No linter or formatter is configured.

## Architecture

Entry point: `JiraToolboxApplication` is a plain `@SpringBootApplication` main. The active profile selects which entry-point bean runs:
- `cli` profile activates `cli/CliRunner` (`@Profile("cli")`, implements `CommandLineRunner`).
- `mcp` profile activates `mcp/JiraToolboxMcpTools` (`@Profile("mcp")`), exposing two MCP `@Tool` methods.

**CLI flow:** CLI args → `CliArgumentParser` → `CliRunner` routes by `ExecutionType` (REVIEW or KANBAN) → service fetches from remote API → transforms data → writes JSON/CSV files under `archive/`.

**MCP flow:** MCP client invokes a tool (`generate_code_review_report` or `generate_kanban_report`) → `JiraToolboxMcpTools` validates dates and delegates to the same services → service writes files under `archive/` and returns `List<Path>` → tool returns a `ReportResult` containing only the file paths (never inline payload).

**Key services:**
- `RemoteJiraService` — Jira REST API client (JQL search with changelog expansion).
- `RemoteBitbucketService` — Bitbucket Server REST API client (PRs, activities, pagination).
- `KanbanDataService` — transforms Jira changelog into status transition timeline; returns `List<Path>` of files written.
- `CodeReviewService` — aggregates Bitbucket PR activities into per-reviewer metrics; delegates file writes to `CodeReviewReportWriter` and returns its `List<Path>`.
- `CodeReviewReportWriter` — writes per-user JSONs + aggregate CSV under `<archiveDir>/<timestamp>/`.

**Supporting components:**
- `path/ArchivePathResolver` — single source of truth for `jiraToolbox.archiveDir`. Builds the kanban filename and exposes the archive base for the writer.
- `service/KanbanDefaults` — holds `BASE_FILTER` (the JQL the kanban flow always applies).
- `mcp/ReportResult` — Java record returned by both MCP tools (`reportType`, `startDate`, `toDate`, `extraJql`, `files`).

**Configuration:** `JiraProperties` binds from `application.properties` via `@ConfigurationProperties`. `CoreConfig` creates the `RestTemplate` and `Clock` beans. `application-mcp.properties` overlays the MCP-only settings (`spring.ai.mcp.server.enabled=true`, banner off, web env none, etc.); the base `application.properties` defaults `spring.ai.mcp.server.enabled=false` so the MCP autoconfig stays inert under the `cli` profile.

**Logging:** `logback-spring.xml` sends logs to stderr under the `mcp` profile (so stdout stays reserved for JSON-RPC frames) and uses Spring Boot's defaults under `cli`. `McpStdoutHygieneTest` is a source-scan test that fails if any production source under `src/main/java` references `System.out`.

**DTOs:** `service/dto/` contains ~40 POJOs (Lombok `@Data`). Subdirectories: `bitbucket/`, `changelog/`, `report/`.

## CLI Arguments

See [docs/cli-user-manual.md](docs/cli-user-manual.md) for full usage, examples, and error reference. CLI args are only consumed by the `cli` profile.

`--type` / `-t` (REVIEW | KANBAN), `--startDate` / `-s`, `--toDate` / `-e`, `--excludeLabels` / `-x` (optional JQL fragment for KANBAN mode)

## MCP Tools (mcp profile)

See [docs/mcp-user-manual.md](docs/mcp-user-manual.md) for client setup and the full tool reference.

- `generate_code_review_report(startDate, toDate)` — runs the REVIEW flow. Returns a `ReportResult` with the file paths written under `archive/<timestamp>/`.
- `generate_kanban_report(startDate, toDate, extraJql?)` — runs the KANBAN flow. Returns a `ReportResult` with the single file path written under `archive/`.

Both tools accept ISO `yyyy-MM-dd` dates and reject inverted ranges (`toDate < startDate`) with `IllegalArgumentException`. They never return report contents inline — the agent reads the files separately.

## Auth

Credentials are set in `application.properties` or via environment. Jira uses Bearer token (`jira.api-token`). Bitbucket uses Bearer token (`bitbucket.token`). Both fall back to Basic Auth with username/password.

## Testing

JUnit 5 + Mockito + AssertJ. Test patterns in use:
- `ApplicationContextRunner` for focused Spring context tests (e.g., `CoreConfigTest`).
- `@SpringBootTest` + `@ActiveProfiles` + `@MockitoBean` for profile smoke tests (`CliProfileSmokeTest`, `McpProfileSmokeTest`) — these verify which beans are present under each profile.
- Plain `@ExtendWith(MockitoExtension.class)` unit tests for component-level coverage (`CliRunnerTest`, `JiraToolboxMcpToolsTest`).
- A source-scan test (`McpStdoutHygieneTest`) for the stdio invariant.

Test resources in `src/test/resources/expected/` contain expected output fixtures.
