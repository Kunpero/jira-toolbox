# MCP Server — User Manual

`jira-toolbox` can run as an MCP (Model Context Protocol) stdio server, exposing the same Kanban and Code-Review report flows that the CLI offers as MCP tools. An MCP client (Claude Desktop, Claude Code, Cursor, etc.) launches the JAR as a subprocess, calls the tools, and reads the resulting files.

The server is **read-only and LLM-free** — it just wraps the existing fetchers and report generators. Analysis happens in the client/chat.

## Prerequisites

- Java 17+ on the machine where the MCP client runs.
- A built JAR: run `./mvnw clean install` from the project root. The output is `target/jira-toolbox-0.0.1-SNAPSHOT.jar`.
- Jira and Bitbucket credentials configured as env vars in the MCP client's `mcpServers` block (recommended — see [Auth](#auth) below). The shipped `application.properties` carries empty defaults for the secret fields, so the JAR boots with no credentials and only fails at the first remote call.

## Configuring an MCP client

Add the server entry to your client's MCP configuration. Use the absolute path to the JAR.

### Claude Desktop / Claude Code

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

After adding the entry, restart the client. The two tools below should appear in the available-tools list.

### Other clients

Any MCP client that can launch a stdio subprocess works. The minimum invocation is:

```
java -jar <jar-path> --spring.profiles.active=mcp
```

The `--spring.profiles.active=mcp` flag is mandatory — without it the JAR runs in CLI mode and waits for `--type` arguments instead of speaking MCP.

## Tools

### `generate_code_review_report`

Generates a code-review report for the configured repositories and the users listed in a markdown file between the given dates. Writes per-user JSON files plus a CSV summary into the archive directory and returns their paths. **Does not return report contents inline** — read the files separately to inspect them.

**Parameters:**

| Name        | Type   | Required | Description                                        |
|-------------|--------|----------|----------------------------------------------------|
| `startDate` | string | yes      | Start of range (inclusive), ISO `yyyy-MM-dd`.      |
| `toDate`    | string | yes      | End of range (inclusive), ISO `yyyy-MM-dd`.        |
| `usersFile` | string | no       | Path to a markdown file with one `- <username>` bullet per line. Omit or leave blank to fall back to `config/usersBNPL.md`. The override is **review-only**; the Kanban tool ignores it. |

**Returns:**

```json
{
  "reportType": "code_review",
  "startDate": "2025-10-01",
  "toDate": "2026-03-03",
  "extraJql": null,
  "files": [
    "/abs/path/archive/2026-04-30_14-22-10/code_review_2026-04-30_14-22-10.csv",
    "/abs/path/archive/2026-04-30_14-22-10/code_review_2026-04-30_14-22-10.json",
    "/abs/path/archive/2026-04-30_14-22-10/code_review_kulich.json",
    "..."
  ]
}
```

The repositories scanned are currently **hardcoded** in `CodeReviewService.prepareReport(...)`. Edit that file to change them. The users aggregated are read from `config/usersBNPL.md` by default; pass a different `usersFile` argument to override per call. To make a different default the persistent fallback for every call from this MCP client (without supplying `usersFile` each time), add `--jiraToolbox.usersFile=/absolute/path` to the launch `args` alongside `--spring.profiles.active=mcp`.

### `generate_kanban_report`

Generates a Kanban flow report (Jira issues with status transitions) for the date range. Writes a single JSON file into the archive directory and returns its path. **Does not return contents inline.**

**Parameters:**

| Name        | Type   | Required | Description                                                       |
|-------------|--------|----------|-------------------------------------------------------------------|
| `startDate` | string | yes      | Start of range (inclusive), ISO `yyyy-MM-dd`.                     |
| `toDate`    | string | yes      | End of range (inclusive), ISO `yyyy-MM-dd`.                       |
| `extraJql`  | string | no       | JQL fragment appended to the base filter with `and`. Same semantics as the CLI's `--excludeLabels`. |

**Returns:**

```json
{
  "reportType": "kanban",
  "startDate": "2025-10-01",
  "toDate": "2026-03-03",
  "extraJql": null,
  "files": ["/abs/path/archive/jira_data_2026-04-30_14-22-10.json"]
}
```

The base JQL filter (projects, statuses) is defined in `service/KanbanDefaults.BASE_FILTER`.

## Errors

The tools throw `IllegalArgumentException` (which surfaces to the agent as a structured MCP tool error) when:

- A date is not parseable as `yyyy-MM-dd` — message names which parameter and the offending value.
- `toDate` is before `startDate`.
- `usersFile` points at a missing path, a directory, or a file with no `- <username>` bullets — message names the path and the specific failure.

Remote API failures (Jira / Bitbucket non-2xx, auth issues, etc.) propagate as `RestTemplate` exceptions and are wrapped by the MCP server into a tool error containing the underlying HTTP status and message. There is no automatic retry — the agent re-invokes the tool if it wants to try again.

## Output location

Both tools write files under `<archiveDir>/`, where `archiveDir` is set by the `jiraToolbox.archiveDir` property (default: `archive` relative to the working directory of the JVM).

- Kanban: `<archiveDir>/jira_data_<timestamp>.json`
- Code review: `<archiveDir>/<timestamp>/code_review_<timestamp>.{json,csv}` plus one `code_review_<user>.json` per aggregated user.

To redirect output, pass `--jiraToolbox.archiveDir=/some/other/path` in the launch args.

## Auth

The MCP server reuses the same credential mechanism as the CLI (see [docs/cli-user-manual.md](cli-user-manual.md)).

- **Jira:** Bearer token via `jira.api-token` (preferred), or Basic Auth via `jira.username` + `jira.password`.
- **Bitbucket Server:** Bearer token via `bitbucket.token` (required — no fallback in code).

**Recommended: pass credentials as env vars in the `mcpServers` block.** Spring Boot's relaxed binding maps `JIRA_API_TOKEN` → `jira.api-token`, `BITBUCKET_TOKEN` → `bitbucket.token`, etc. Tokens stay out of the process arg list (which is visible to `ps`) and out of the repo:

```json
{
  "mcpServers": {
    "jira-toolbox": {
      "command": "java",
      "args": [
        "-jar", "/abs/path/to/jira-toolbox-0.0.1-SNAPSHOT.jar",
        "--spring.profiles.active=mcp"
      ],
      "env": {
        "JIRA_USERNAME": "your-jira-username",
        "JIRA_BASE_URL": "https://jira.example.com",
        "JIRA_API_TOKEN": "...",
        "BITBUCKET_BASE_URL": "https://bitbucket.example.com/stash",
        "BITBUCKET_TOKEN": "..."
      }
    }
  }
}
```

The `/setup-mcp` slash command (or the `configuring-jira-toolbox-mcp` skill) walks through this interactively and writes the file for you.

Alternative: `application.properties` (rebuilt into the JAR) or `--<key>=<value>` launch args. Both are discouraged for secrets — the first commits them to git, the second exposes them in the process list.

## Troubleshooting

**"Tool list is empty in my MCP client."** Confirm the client launched the JAR with `--spring.profiles.active=mcp`. Without that flag, the process boots into CLI mode and never speaks MCP. Check the client's server log for stderr output from the JVM.

**"Tool calls hang."** Make sure no log output is going to stdout — the MCP protocol uses stdout for JSON-RPC frames. Under the `mcp` profile, `logback-spring.xml` redirects all logging to stderr; if you've added a custom logger or `System.out.println` in the codebase, the regression-guard test `McpStdoutHygieneTest` will catch it locally. Re-run `./mvnw test` after any change.

**"Credentials don't seem to take effect."** Edits to env vars in the `mcpServers` block require restarting the MCP client (the JVM is launched once at client startup). If you edited `application.properties` instead, the JAR must be rebuilt (`./mvnw clean install`) — but prefer the env-var path; see [Auth](#auth).

**"Files are written, but the agent says they don't exist."** Check the directory the JVM was launched from — the default `archive/` is relative to the JVM's working directory, which the MCP client controls. Setting `--jiraToolbox.archiveDir=/absolute/path` removes the ambiguity.

**"Tool returns `files: []`."** The Kanban flow currently short-circuits when any single Jira issue has no status transitions — see [docs/superpowers/follow-ups/2026-05-01-mcp-server-review-followups.md](superpowers/follow-ups/2026-05-01-mcp-server-review-followups.md) for the known issue and planned fix. As a workaround, narrow the date range until you find a window without affected issues.
