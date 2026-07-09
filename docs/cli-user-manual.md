# Jira Toolbox CLI — user manual

The application runs as a Spring Boot command-line tool. All input is passed as **space-separated flags and values** (two tokens per option: flag, then value).

## Execution modes (`--type` / `-t`)

| Value     | Purpose |
|-----------|---------|
| `review`  | Generate a code review report for the date range. |
| `kanban`  | Fetch kanban/issue-transition data for the date range and write JSON. |

`--type` is **case-insensitive**; surrounding whitespace on values is trimmed.

## Required and optional flags

| Long form        | Short | Required | Meaning |
|------------------|-------|----------|---------|
| `--type`         | `-t`  | yes      | `review` or `kanban` |
| `--startDate`    | `-s`  | yes      | Range start (inclusive), see dates below |
| `--toDate`       | `-e`  | yes      | Range end (inclusive), see dates below |
| `--excludeLabels`| `-x`  | no       | **Kanban only:** extra JQL fragment (see below) |
| `--usersFile`    | `-u`  | no       | **Review only:** path to the markdown users file (see below) |

Each flag may appear **at most once** (including short/long aliases: they map to the same option).

## Date format

Use **`yyyy-MM-dd`** (ISO local date), for example `2025-10-01`. Invalid or non-ISO strings produce a parse error naming the offending flag. **`--startDate` must be on or before `--toDate`** (same day is allowed); if the range is reversed, parsing fails with a clear message.

## `--excludeLabels` / `-x` (kanban)

- **Only valid when** `--type` is `kanban`. For `review`, passing this flag is rejected.
- The value is a **JQL fragment** (not a full query). The application appends ` and ` plus your fragment to an internal base filter that scopes project, status, and related criteria.
- Example fragment: `(labels not in (new_developer,outlier) or labels is empty)`  
  Quote or escape as needed for your shell so the fragment is one argument.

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

## Example commands

**Review report**

```bash
java -jar jira-toolbox.jar --type review --startDate 2025-10-01 --toDate 2026-03-03
```

**Review report against a specific users file**

```bash
java -jar jira-toolbox.jar --type review --startDate 2025-10-01 --toDate 2026-03-03 \
  --usersFile config/usersBNPL.md
```

**Kanban data with label filter**

```bash
java -jar jira-toolbox.jar -t kanban -s 2025-10-01 -e 2026-03-03 \
  -x '(labels not in (new_developer,outlier) or labels is empty)'
```

(Adjust the `java -jar` line to however you run the app today.)

## Output files

Files are written under the **process working directory** using a timestamp from **run time** (`yyyy-MM-dd` and `HH-mm-ss`).

| Mode    | Files |
|---------|--------|
| `review` | `code_review_<date>_<time>.json` and a sibling `code_review_<date>_<time>.csv` |
| `kanban` | `jira_data_<date>_<time>.json` |

Exact names depend on the clock at startup.

## Common errors and fixes

On parse failure, stderr prints the error plus the **usage** block from the CLI parser. That block reminds you that **`--startDate`/`-s` must be on or before `--toDate`/`-e`** (both days inclusive); swapping them triggers the error in the table below.

| Message (typical) | Cause | What to do |
|-------------------|--------|------------|
| `Unknown argument: …` | Unrecognized flag | Use only `--type`/`-t`, `--startDate`/`-s`, `--toDate`/`-e`, `--excludeLabels`/`-x`. |
| `Missing value for argument: …` | Flag with no following token (often **last** on the command line) | Add the value after the flag, or remove a stray trailing flag. |
| `Missing required argument: …` | Required flag omitted | Supply `--type`, `--startDate`, and `--toDate` (or their short forms). |
| `Duplicate argument: …` | Same option given twice | Remove the duplicate (including mixing `-t` and `--type`). |
| `Unsupported --type: …` | Value is not `review` or `kanban` | Fix the spelling; type is case-insensitive. |
| `Invalid date for …` | Date not `yyyy-MM-dd` | Use ISO dates, e.g. `2026-03-31`. |
| `--startDate must be on or before --toDate` | Range end is before the start | Put the earlier day on `--startDate`/`-s` and the later (or same) day on `--toDate`/`-e`. |
| `--excludeLabels is only supported for kanban` | `-x` / `--excludeLabels` with `review` | Drop the flag for review, or switch to `kanban`. |
| `--usersFile is only supported for review` | `-u` / `--usersFile` with `kanban` | Drop the flag for kanban, or switch to `review`. |
| `Invalid path for --usersFile: …`      | Path string is malformed (e.g. embeds a NUL byte) | Use a normal filesystem path. |
| `Users file not found: …`              | Path passed to `--usersFile` (or the default) does not exist | Check the path; create the file or pass an existing one. |
| `Users file path is a directory: …`    | Path resolves to a directory, not a file | Point at the file inside that directory. |
| `Users file … contains no usernames (expected lines starting with '- ')` | File has no parseable bullets | Add one or more `- <username>` lines. |

On failure, the application prints the error and a short **usage** summary to standard error, then stops.
