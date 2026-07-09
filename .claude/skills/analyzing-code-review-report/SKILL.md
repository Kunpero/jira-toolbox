---
name: analyzing-code-review-report
description: Use when the user asks to analyze a generated code-review report (the JSON/CSV files under `archive/<timestamp>/` produced by `generate_code_review_report`) and wants a statistics overview plus per-person feedback.
---

# Analyzing a Code-Review Report

## Overview

`generate_code_review_report` writes one CSV summary, one aggregate JSON, and one JSON per user into `archive/<timestamp>/`. This skill turns those files into a written analysis with two halves:

1. **Statistical overview** — totals, ratios, outliers across the team.
2. **Per-person feedback** — observed style and patterns based on the actual comments each person left.

## When to Use

- "Analyze the code-review report in `archive/2026-05-01_11-23-41/`."
- "Make a code-review feedback report."
- After the user just ran `generate_code_review_report` and asks for a summary / writeup.

**Do NOT use for:**
- The Kanban report — different schema.
- Generating the report itself — that is the MCP tool's job. This skill consumes the tool's output.

## Input layout

```
archive/<timestamp>/
  code_review_<timestamp>.csv     # per-user totals, 1 row per user — read this
  code_review_<timestamp>.json    # aggregate of all per-user data — DO NOT READ
  code_review_<username>.json     # per-user file — read each one separately
```

**Read the small files, skip the big one.** The aggregate JSON is the union of every per-user JSON and is typically 10k+ lines. The CSV plus the seven per-user JSONs cover the same data and are 5–10× smaller per file.

## What the fields mean

A per-user file is keyed by username; the value is a list of PRs that user **was active on, authored by other team members** (the user is *not* the PR author). Each entry:

| Field | Meaning |
|---|---|
| `title` | PR title |
| `reviewedCount` | Times this user marked the PR as **"Needs Work"** (NOT "did review at all") |
| `approvedCount` | Times this user clicked Approve |
| `unapprovedCount` | Times this user retracted their approval |
| `comments[]` | Top-level comments by this user. Each may have nested replies in `comments[i].comments` (replies can be from anyone). |

CSV columns: `username, pullRequestCount, reviewedCount, approvedCount, commentsCount` — totals across the date range. `commentsCount` = top-level comments only (nested replies not counted).

> ⚠️ `reviewedCount` is misleading at first glance — it counts "Needs Work" actions, not "reviewed at all". A high value means lots of change requests. Pair it with `approvedCount` to read review volume properly.

> ⚠️ `pullRequestCount` is **not** "PRs the user actively reviewed". It is the number of PR entries in their per-user JSON, which equals "team PRs in the window NOT authored by this user". Many of those entries have all-zero counts — the user did nothing on them. Use the action metrics (`reviewedCount` / `approvedCount` / `commentsCount`) for real engagement.

## Task-key deduplication (cherry-picks, hotfixes, master/release variants)

The same logical task surfaces as multiple PR titles — original feature branch, master merge, cherry-picks per release, "Pull request #NNN: …" mirror entries. Examples that all map to the same task `BNPL-617`:

```
BNPL-617-335: cherrypick
BNPL-617-335: cherry
BNPL-617-334 cherrypick
Pull request #479: BNPL-617 | RBS2-5951
```

To avoid inflating per-user counts (a single review of a feature plus its 3 cherry-picks looks like 4 reviews), the analysis MUST also produce **task-deduplicated** counts in addition to PR-level counts.

**Extract the task key with a regex on the PR title** — first match wins:

```
([A-Z][A-Z0-9]*-\d+)
```

This matches `BNPL-617`, `WHEEL-185`, `RBS2-5973`, `SBBNPL-3262`, `OFD-295`, `LIBS-638`, etc. The greedy `\d+` consumes only the digit run, so `BNPL-617-335` correctly extracts `BNPL-617`.

**Titles without a key** (e.g. `refactoring`, `Fix OfdModelBuilderTest`, `1.335.2-SNAPSHOT`) — fall back to using the title itself as the dedup key. Don't drop them.

**Aggregation per user** (group PRs by extracted key, then for each group):

| Output column | Definition |
|---|---|
| `uniqueTasks` | Count of distinct keys where the user did anything (NW or approved or commented in **any** variant) |
| `tasksNeedsWork` | Distinct keys with `reviewedCount > 0` in any variant |
| `tasksApproved` | Distinct keys with `approvedCount > 0` in any variant |
| `tasksCommented` | Distinct keys with non-empty `comments` in any variant |

This collapses cherry-pick noise and tells you "how many distinct work items did this person actually engage with" — a much truer picture of reviewing breadth than `pullRequestCount`.

## How to compute (no scripts)

**Do not write Python, jq, awk, or any other helper script** to crunch these numbers — not for the dedup tables, not for the PR-level totals, not for ratios. Read the JSONs with the Read tool, apply the task-key regex by eye, group and count in-line as you write the analysis. The data is small (one CSV row per user, plus 7 per-user JSONs of 800–3000 lines each); a careful read is the right tool.

Why this rule:
- Reading the comments is the whole point of the per-person feedback section. A script that only counts numbers tempts you to skip the qualitative read entirely.
- The dedup grouping requires you to see the variant titles side-by-side and notice surprises (a hotfix branch, a non-keyed `refactoring` PR, an "OFD-295" sneaking into a `BNPL-` heavy run). A regex script normalises away exactly the things worth noticing.
- Shelling out adds an opaque step the user can't verify by re-reading the analysis.

If a number feels too tedious to count by hand, that's a signal to question whether the metric is meaningful enough to include — not a signal to write a script.

## Process

### 1. Locate the run directory

If the user gave a path, use it. Otherwise pick the newest:

```bash
ls -dt /Users/pero/IdeaProjects/jira-toolbox/archive/*/ | head -1
```

### 2. Read the CSV

It's tiny (~10 lines). Pull totals, derive ratios — `approvedCount / pullRequestCount`, `commentsCount / pullRequestCount` — spot outliers.

### 3. Read each per-user JSON

One Read call per file. **Skip bot accounts** — `ai.jira` is the project's automation user. Mention it once in the overview as a bot and exclude it from the per-person section.

For each human user, look for:

- **Volume & spread**: how many PRs touched, how many comments — concentrated on a few PRs (deep) or spread across many (broad)?
- **Tone & style**: substantive (points out a bug, suggests a refactor, asks a clarifying question) vs filler ("ok", emoji, "+1").
- **Engagement depth**: do nested replies show real back-and-forth, or are comments fire-and-forget?
- **Approve vs Needs-Work balance**: 0 approves with many comments may signal a critical-only reviewer; 0 comments with many approves may signal a rubber-stamper.
- **Recurring themes**: if the same kind of feedback shows up across PRs (e.g. always flags missing tests, always pushes for constructor injection), call it out — it is a personal pattern.

### 4. Write the analysis

Output a markdown file at `archive/analyses/code_review_analysis_<timestamp>.md` — a **separate** `analyses/` directory (a sibling of the run dirs), **not** inside the run dir. The `<timestamp>` in the filename MUST match the run directory's timestamp so the analysis links back to its report (e.g. run `archive/2026-07-08_19-04-03/` → `archive/analyses/code_review_analysis_2026-07-08_19-04-03.md`). `Write` creates `archive/analyses/` if it doesn't exist. Then echo a brief summary in chat (≤10 lines).

Start the file with a **Report** line linking back to the run dir and its CSV/JSON (relative path `../<timestamp>/…`) so the two are navigable from each other. The file MUST contain **two overview tables** — PR-level (raw) and task-deduplicated — plus per-person feedback.

```markdown
# Code Review Analysis — <date range>

**Report:** [`archive/<timestamp>/`](../<timestamp>/) — CSV `code_review_<timestamp>.csv`, aggregate JSON, per-user JSONs.

## Overview (PR-level)
| User | PRs in scope | Needs Work | Approved | Comments | Approve % | Comments/PR |
| ... |

## Overview (deduplicated by task key)
| User | Unique tasks | Tasks NW | Tasks Approved | Tasks Commented |
| ... |

> See "Task-key deduplication" in the skill — variants like `BNPL-617`, `BNPL-617-335 cherrypick`, `cherry BNPL-617 to 1.332.x` collapse to a single task `BNPL-617`.

Highlights:
- Most active by comments: …
- Most approvals: …
- Highest Needs-Work rate (task-dedup): …
- Bots: ai.jira (excluded from per-person feedback)

## Per-Person Feedback

### <username>
- **Activity**: 100 approved / 62 NW / 80 comments across N unique tasks (M raw PR entries — cherry-picks etc.)
- **Style**: <1–2 sentences>
- **Strengths**: <bullets>
- **Watch-outs**: <bullets>
- **Examples**: paraphrase or quote ≤2 sentences from real comments. Do not dump full comment bodies.
```

When discussing volume/breadth in the per-person section, prefer the **task-dedup** numbers — they describe real engagement. Use raw PR counts only when the inflation itself is the point (e.g. "60 % of his approves are cherry-pick rubber-stamps").

## Privacy & tone

The data contains real review comments from real teammates. The analysis must be **constructive and respectful**:

- Do not paste long comment bodies verbatim. Paraphrase, or quote ≤2 sentences for illustration.
- Frame "watch-outs" as patterns to consider, not personal criticism.
- Do not infer sensitive content (HR-adjacent, performance-rating language). Stick to observable review behaviours.

## Common Mistakes

| Mistake | Fix |
|---|---|
| Reading `code_review_<timestamp>.json` (the aggregate). | Skip it. Read CSV + per-user files. |
| Treating `reviewedCount` as "reviewed at all". | It is "Needs Work" clicks. Pair with `approvedCount`. |
| Treating `pullRequestCount` as "PRs the user reviewed". | It is "PRs in scope, not authored by the user". Many entries are all-zero. Use action metrics for engagement. |
| Skipping the task-dedup table — counting cherry-picks as separate PRs. | Always emit BOTH overview tables. Cherry-picks of the same task collapse to one task key (e.g. `BNPL-617`). |
| Writing a Python / jq / awk script to compute the dedup numbers. | Don't. Read the JSONs and group the titles by eye. See "How to compute (no scripts)". The dataset is small enough; scripting tempts you to skip the qualitative read. |
| Treating per-user PR list as PRs the user **authored**. | They are PRs the user **was active on, authored by someone else**. |
| Producing only stats, no per-person feedback. | Both halves are required. The qualitative half lives in `comments[]`. |
| Including `ai.jira` in per-person feedback. | It is a bot. Note it in the overview, exclude from per-person section. |
| Pasting full comment text into the report. | Paraphrase or trim to ≤2 sentences. |
| Forgetting to write the analysis file and only printing in chat. | Always write the file; chat gets a brief summary on top. |
| Writing the analysis inside the run dir (`archive/<ts>/analysis.md`). | Write to `archive/analyses/code_review_analysis_<ts>.md` — a separate `analyses/` dir, timestamp in the filename. |

## Quick Reference

```text
Inputs:    archive/<ts>/code_review_<ts>.csv      (read first — overview)
           archive/<ts>/code_review_<user>.json   (read each — qualitative)
Skip:      archive/<ts>/code_review_<ts>.json     (aggregate; redundant + huge)
Bots:      ai.jira (exclude from per-person feedback)
Task key:  ([A-Z][A-Z0-9]*-\d+)  — first match in title; fall back to title itself
Tables:    PR-level + task-deduplicated (both required)
Output:    archive/analyses/code_review_analysis_<ts>.md  (separate dir; <ts> matches run dir)  +  short chat summary
```
