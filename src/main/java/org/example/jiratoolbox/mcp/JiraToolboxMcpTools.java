package org.example.jiratoolbox.mcp;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;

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
    private final UsersFileLoader usersFileLoader;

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

    @Tool(name = "generate_kanban_report",
            description = "Generates a Kanban flow report (Jira issues with status transitions) for the date range. " +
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
        log.info("Generating kanban report from {} to {} (extraJql={})", start, end, normalizedExtra);
        List<Path> written;
        try {
            written = kanbanDataService.getProjectData(start, end, outputPath, filter);
        } catch (ResourceAccessException ex) {
            throw upstreamUnreachable(ex);
        }
        log.info("Generated kanban report with {} file(s)", written.size());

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

    private static IllegalStateException upstreamUnreachable(ResourceAccessException ex) {
        return new IllegalStateException(
                "Could not reach the upstream server (Jira/Bitbucket). " +
                "Ask the user whether their FortiClient VPN is enabled and they are connected to the corporate network, then retry. " +
                "Original error: " + ex.getMessage(), ex);
    }
}
