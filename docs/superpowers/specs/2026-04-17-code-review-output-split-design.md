# Code Review Output — Folder & Per-User Split

**Date:** 2026-04-17
**Scope:** `CodeReviewService` output layout refactor

## Goal

Reorganize the REVIEW-mode output so each run produces:

1. A dedicated subdirectory under `codeReviewResults/` (keeps the project root clean)
2. The existing aggregate JSON + CSV
3. One per-user JSON file with the same shape as the aggregate, filtered to that user

Also: delete the unused `prepareReportV1` pathway.

## On-disk Layout

```
codeReviewResults/
  2026-04-17_14-30-00/
    code_review_2026-04-17_14-30-00.json     # aggregate: Map<String, List<PullRequestData>>
    code_review_2026-04-17_14-30-00.csv      # aggregate CSV: username,pullRequestCount,reviewedCount,approvedCount,commentsCount
    code_review_kulich.json                   # per-user: Map<String, List<PullRequestData>> with single entry {"kulich": [...]}
    code_review_pantileev.json
    ...
```

Timestamp format: `yyyy-MM-dd_HH-mm-ss` (matches current `JsonUtil` convention).

## Components

### New: `CodeReviewReportWriter`

Location: `org.example.jiratoolbox.service.CodeReviewReportWriter` (Spring `@Service`).

Public API:

```java
public class CodeReviewReportWriter {
    // Constructor: baseDir defaults to Path.of("codeReviewResults").
    // Overloaded constructor takes an explicit Path for tests.
    public CodeReviewReportWriter();
    CodeReviewReportWriter(Path baseDir); // package-private, for tests

    public void write(Map<String, List<PullRequestData>> reportData) throws IOException;
}
```

Responsibilities:

- Compute run directory: `{baseDir}/{yyyy-MM-dd_HH-mm-ss}/`
- `Files.createDirectories(runDir)`
- Serialize aggregate map → `code_review_{date}_{time}.json`
- Serialize aggregate CSV → `code_review_{date}_{time}.csv` (same columns as today: `username,pullRequestCount,reviewedCount,approvedCount,commentsCount`)
- For each `(user, prs)` in the map: serialize `Map.of(user, prs)` → `code_review_{user}.json`
- One shared `ObjectMapper` configured with `JavaTimeModule` + `INDENT_OUTPUT` + `disable(WRITE_DATES_AS_TIMESTAMPS)`
- Log each written file path (matches existing `log.info("Wrote ... to {}", path)`)

Private helpers: `renderCsv(Map)`, `writeJson(Path, Object)`.

### Modified: `CodeReviewService`

- `prepareReportV2` keeps all fetch/transform logic. The tail (JSON + CSV writing) is replaced with a single call: `reportWriter.write(map);`
- New field: `private final CodeReviewReportWriter reportWriter;` — injected via Lombok `@AllArgsConstructor`.
- Delete `prepareReportV1()` (dead code — only self-referenced; `JiraToolboxApplication` calls V2 only).
- Delete `groupActivitiesByUser(...)` (only used by V1).
- Remove imports no longer needed: `BitbucketReportActivity`, `BitbucketReportComment`, `BitbucketReportUser`, `BitbucketUser`, `Instant`, `LocalDateTime`, `Objects`, `Set`, `SerializationFeature`, `JavaTimeModule`, `ObjectMapper`, `Files`, `Path`, `StandardCharsets`, and the static `getJsonFilePathForCodeReview` import.

### Modified: `JsonUtil`

- Remove `getJsonFilePathForCodeReview()` — path/filename logic moves into `CodeReviewReportWriter`.
- `getJsonFilePath()` (used by KANBAN mode) is untouched.

### Modified: `.gitignore`

Add:

```
codeReviewResults/
```

## Per-User File Format

Same JSON shape as aggregate:

```json
{
  "kulich": [
    { "title": "...", "reviewedCount": 3, "approvedCount": 2, "unapprovedCount": 0, "comments": [...] },
    ...
  ]
}
```

Rationale: downstream tools can consume aggregate and per-user files with the same parser.

## Testing

New test: `CodeReviewReportWriterTest` (JUnit 5 + AssertJ, no Spring context).

Test cases:

1. **Full report:** given a map with 3 users, `write(map)` produces:
   - A timestamped subdirectory under the injected base dir
   - `code_review_{date}_{time}.json` deserializes back to the original map
   - `code_review_{date}_{time}.csv` has the correct header and one row per user with correct counts
   - Three `code_review_{user}.json` files, each a single-entry map matching the user's slice
2. **Empty map:** aggregate JSON is `{}`, CSV has only the header row, no per-user files are created, run directory still exists
3. **Filesystem isolation:** tests use JUnit `@TempDir`, passed to the package-private `CodeReviewReportWriter(Path)` constructor

`JiraToolboxApplicationTest` remains unchanged — it only verifies the service is invoked, not output.

## Non-Goals

- No changes to KANBAN mode output
- No change to the CLI interface
- No change to the aggregate CSV column set
- No per-user CSV files (aggregate CSV already has per-user rows)
- No retroactive update to `prepareReportV1` (deleted instead)

## Migration / Compatibility

Existing consumers read files from the project root. After this change, files land in `codeReviewResults/{run}/`. Since the archive folder already collects prior outputs by hand, this is net-positive. No config flag needed.
