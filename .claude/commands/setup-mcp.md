# Set up the jira-toolbox MCP server

Configure the `jira-toolbox` MCP server in the user's MCP client by following the project-scoped `configuring-jira-toolbox-mcp` skill from start to finish.

## What to do

1. Invoke the `configuring-jira-toolbox-mcp` skill via the `Skill` tool.
2. Walk through **every step in order** as documented in the skill. Do not skip steps. Do not summarize the procedure into a single message — the skill is meant to be executed interactively, one step at a time.
3. Use `AskUserQuestion` (load via `ToolSearch` if not yet available) to gather credentials one prompt per call. Read `src/main/resources/application.properties` first so you can pre-populate sensible defaults for non-secret fields (`jira.username`, `bitbucket.base-url`).
4. Honor the skill's "Iron Rule": tokens go in the MCP client's local config as **environment variables**, never in `application.properties`, never in `args`, never committed.
5. At the end, give the user the verification checklist from the skill's Step 7 (restart client → list tools → run a small test call).

If you encounter a situation the skill doesn't clearly cover, stop and ask the user before proceeding.

Arguments: $ARGUMENTS
