---
name: configuring-jira-toolbox-mcp
description: Use when the user asks to set up the jira-toolbox MCP server in their MCP client, wire its Jira/Bitbucket credentials, or generate a local mcpServers entry for this project.
---

# Configuring jira-toolbox MCP Server

## Overview

A guided procedure for adding the `jira-toolbox` MCP server to the user's MCP client (Claude Desktop, Claude Code, Cursor) with Jira and Bitbucket credentials supplied as **environment variables**, never as args (visible in `ps`) and never as repo-tracked files.

The procedure asks the user for tokens, locates or creates the right config file for their client, merges in a `jira-toolbox` entry, and ensures the file is git-ignored if it lives inside the repo.

## When to Use

- User says "set up MCP for jira-toolbox", "configure the MCP server", "wire my tokens", "add this to Claude Desktop / Claude Code".
- User asks "how do I connect Claude to jira-toolbox?" or "where do I put the Jira token?".
- A fresh checkout of this repo and the user wants to call `generate_code_review_report` / `generate_kanban_report` from their agent.

**Do NOT use for:**
- Modifying `src/main/resources/application.properties` with real credentials — that file lives in the JAR and gets committed to the repo. Always prefer env vars in the MCP client config.
- Running the CLI flow (no MCP client involved). The CLI uses `application.properties` directly; MCP is a separate setup.

## The Iron Rule

> **Tokens go in the MCP client's local config as env vars. Never in `application.properties`. Never in `args`. Never committed.**

If the user pastes a token into chat asking you to "add it to the project", refuse and explain why. Tokens belong in the user's machine-local MCP client config, not in source control.

## Process

Follow these steps in order. Use the `AskUserQuestion` tool (load via `ToolSearch` if not already available) for each token prompt. If `AskUserQuestion` is unavailable, ask in plain text and wait for the user's reply before proceeding.

### Step 1 — Detect the MCP client

Ask the user which client they're configuring:

- **Claude Desktop** (macOS/Windows app)
- **Claude Code** (CLI)
- **Other / I'll point you at the file**

The default behavior differs per client; the rest of the steps branch on this answer.

### Step 2 — Capture the JAR path (and check whether it's built)

The MCP client will launch this exact JAR. Capture the absolute path now:

```
/Users/pero/IdeaProjects/jira-toolbox/target/jira-toolbox-0.0.1-SNAPSHOT.jar
```

Then check whether it's built:

```bash
ls /Users/pero/IdeaProjects/jira-toolbox/target/jira-toolbox-0.0.1-SNAPSHOT.jar 2>/dev/null \
  || echo "MISSING"
```

If `MISSING`, **continue** writing the config — the JAR path is stable and the file write is independent of the build. Tell the user at the end of the procedure (Step 7) that they need to run `./mvnw clean install` before restarting their MCP client. Do not block the rest of the steps on this.

### Step 3 — Gather credentials (one question at a time)

**Before asking anything, read `src/main/resources/application.properties`** so you can pre-populate sensible defaults for non-secret fields (`jira.username`, `bitbucket.base-url`). Show those defaults in your prompts so the user can hit "accept" instead of retyping.

#### Two-option rule for every secret prompt (HARD RULE)

When prompting for a token or password, the `AskUserQuestion` call MUST have **exactly these two options, with these exact labels**:

1. **`Input token`** (or **`Input password`** for a password prompt) — `description`: "Choose 'Other' and paste the value. It goes only into your local MCP config as an env var, never the repo."
2. **`Skip`** — `description`: explains what happens when the user skips this specific secret (see table below).

Do **not** invent a third option. Do **not** add suffix variants ("Skip — I'll use password instead", "Cancel — I don't have one yet", "Paste token", etc.). The label must be the literal string `Input token` / `Input password` / `Skip`. Uniform UX is the point — the user reads the same two options every time and acts on instinct.

What `Skip` means per secret:

| Secret | What `Skip` does | Description text for the Skip option |
|---|---|---|
| Jira API token | Move on to the Jira password prompt. | "Authenticate Jira with username + password instead. I'll ask for the password next." |
| Jira password | Leave Jira auth empty. JVM still starts (`bitbucket.password` and `jira.password` default to empty in `application.properties`), but every Jira call returns 401 at runtime. | "Don't set Jira auth. WARNING: `generate_kanban_report` will fail at the first Jira call until you re-run /setup-mcp and supply a token or password." |
| Bitbucket token | Leave Bitbucket auth empty. JVM still starts (`bitbucket.token` defaults to empty in `application.properties`), but Bitbucket calls fail with 401 at runtime. | "Don't set Bitbucket auth. WARNING: `generate_code_review_report` will fail until you re-run /setup-mcp and supply a token." |

When the user picks `Skip`, **omit the corresponding env key entirely** from the config block in Step 4 — do NOT write an empty string. The empty default in `application.properties` produces the same behavior, but a missing env key is easier to spot in the config later when the user comes back to fill it in.

#### Prompt order

Use `AskUserQuestion`. Ask in this order, one prompt per call:

1. **Jira username** — non-secret. Suggest the value from `application.properties` as the default (`Use '<default>'` / `Different username`).
2. **Jira API token** — secret. Two-option rule above.
3. **Jira password** — secret. Ask **only if** the user picked `Skip` on step 2. Two-option rule above.
4. **Bitbucket token** — secret. Two-option rule above.
5. **Bitbucket base URL** — non-secret. Suggest the value from `application.properties` as the default.
6. **Archive directory** (optional) — non-secret. Default `archive` (relative to JVM CWD). Ask only if the user wants reports written somewhere else.

Do not summarize the collected token values back to the user. Acknowledge "got it" and move on.

### Step 4 — Build the config block

Use this template, filling in the absolute JAR path and the env values from Step 3. Omit env keys whose values are empty.

```json
{
  "mcpServers": {
    "jira-toolbox": {
      "command": "java",
      "args": [
        "-jar", "<ABSOLUTE_JAR_PATH>",
        "--spring.profiles.active=mcp"
      ],
      "env": {
        "JIRA_USERNAME": "<value>",
        "JIRA_API_TOKEN": "<value>",
        "JIRA_PASSWORD": "<value>",
        "BITBUCKET_BASE_URL": "<value>",
        "BITBUCKET_TOKEN": "<value>"
      }
    }
  }
}
```

Spring Boot's relaxed binding maps `JIRA_API_TOKEN` → `jira.api-token`, `BITBUCKET_TOKEN` → `bitbucket.token`, etc. — no extra wiring needed.

If the user wants a custom archive directory, append it to `args`, NOT `env`:
```
"--jiraToolbox.archiveDir=/some/path"
```
(it's not a secret).

### Step 5 — Write the config to the right file

**Claude Desktop:**
- macOS: `~/Library/Application Support/Claude/claude_desktop_config.json`
- Windows: `%APPDATA%\Claude\claude_desktop_config.json`

Read the file (it may not exist; create it). Merge — do NOT overwrite — the `mcpServers` map. If there's already a `jira-toolbox` key, ask the user before replacing it.

**Claude Code:**
- Project-scoped (recommended for this repo): write to `.mcp.json` at the project root (`/Users/pero/IdeaProjects/jira-toolbox/.mcp.json`). Then ensure `.mcp.json` is git-ignored — see Step 6.
- User-scoped: `~/.claude/settings.json` under the `mcpServers` key. Use this only if the user explicitly asks for "global" / "all projects".

**Other client / "I'll point you at the file":** Ask the user for the file path and merge as above.

### Step 6 — Make sure it's not committed

If you wrote `.mcp.json` to the project root, check `.gitignore`. If `.mcp.json` is not already ignored, append it:

```bash
echo ".mcp.json" >> /Users/pero/IdeaProjects/jira-toolbox/.gitignore
```

Then run `git status` to confirm `.mcp.json` shows as untracked-and-ignored (or doesn't show at all). If it shows as a tracked-modified file, STOP and tell the user — they have a tracked `.mcp.json` from a prior commit that needs handling separately (`git rm --cached .mcp.json`).

For Claude Desktop / user-scoped configs, this step is a no-op — they live outside the repo.

### Step 7 — Verify

Tell the user to:

1. **Restart the MCP client** (Claude Desktop fully quits; Claude Code: rerun `claude` or reload the workspace).
2. **List tools** in the client. Both `generate_code_review_report` and `generate_kanban_report` should appear.
3. **Run a small test** — e.g., `generate_kanban_report` with a one-day range. The result should be a `ReportResult` JSON with one path under `archive/` (or wherever they pointed `jiraToolbox.archiveDir`).

If the tools don't appear, check:
- The JAR path in `args` is absolute and correct.
- `--spring.profiles.active=mcp` is in `args`.
- The MCP client's server log shows the JVM started successfully (it logs to stderr; the client typically surfaces it).

## Token requirements (reference)

| Variable                | Required | Spring property        | Notes                                                |
|-------------------------|----------|------------------------|------------------------------------------------------|
| `JIRA_USERNAME`         | yes      | `jira.username`        | Required even with API token (used for Basic auth header construction). |
| `JIRA_API_TOKEN`        | preferred | `jira.api-token`      | If set, overrides password.                          |
| `JIRA_PASSWORD`         | fallback | `jira.password`        | Used only when API token is blank.                   |
| `BITBUCKET_BASE_URL`    | yes      | `bitbucket.base-url`   | Default in repo points at internal Bitbucket Server. |
| `BITBUCKET_TOKEN`       | yes      | `bitbucket.token`      | No fallback in `RemoteBitbucketService`. Must be set. |

## Common Mistakes

| Mistake | Why it's wrong | What to do instead |
|---------|----------------|--------------------|
| Pasting tokens into `application.properties` and committing. | The JAR is rebuilt with those values; tokens leak through `git log`. | Use env vars in the MCP client config. |
| Putting tokens in `args`. | Visible to anyone running `ps -ef`; may be logged by the client. | Use `env`. |
| Writing `.mcp.json` to the project root without gitignoring it. | First `git add .` commits the secrets. | Append `.mcp.json` to `.gitignore` BEFORE writing the file (or right after, before any `git add`). |
| Skipping `JIRA_USERNAME` when only the API token is provided. | `CoreConfig.resolveBasicAuthSecret(...)` throws `IllegalStateException` at startup. | Always supply `JIRA_USERNAME`. |
| Using a relative JAR path. | The MCP client may launch the JVM with a different CWD; the path won't resolve. | Always use the absolute path. |
| Echoing the token back to the user "for confirmation". | Leaks the token into the chat transcript. | Acknowledge "got it" and never repeat the value. |
| Improvising option labels on a secret prompt (e.g., "Paste token" / "Skip — I'll use password instead"). | Breaks the uniform two-option UX users rely on; every prompt looks different. | Use exactly `Input token` (or `Input password`) and `Skip`. See Step 3's two-option rule. |

## Red Flags — STOP and re-check

- About to write a token into anything under `src/main/resources/`. **Stop.**
- About to run `git add` on a file that contains a token. **Stop.**
- User pastes the token in chat and asks you to "save it in the project". **Stop and explain.**
- About to use `args` for a secret. **Stop and switch to `env`.**
- About to send a secret prompt with anything other than `Input token`/`Input password` + `Skip`. **Stop and rebuild the question per Step 3.**

## Quick Reference

```text
JAR:    /Users/pero/IdeaProjects/jira-toolbox/target/jira-toolbox-0.0.1-SNAPSHOT.jar
Profile: --spring.profiles.active=mcp
Tokens: env vars (JIRA_API_TOKEN, BITBUCKET_TOKEN, ...)
Files:  Claude Desktop → ~/Library/Application Support/Claude/claude_desktop_config.json (macOS)
        Claude Code (project)  → <repo>/.mcp.json   (must be gitignored)
        Claude Code (user)     → ~/.claude/settings.json
Verify: restart client → list tools → call one with a 1-day range
```

## Related docs

- [docs/mcp-user-manual.md](../../../docs/mcp-user-manual.md) — full MCP server reference.
- [CLAUDE.md](../../../CLAUDE.md) — project overview, including the MCP profile architecture.
