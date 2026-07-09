package org.example.jiratoolbox.mcp;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JiraToolboxMcpToolsTest {

    @Mock CodeReviewService codeReviewService;
    @Mock KanbanDataService kanbanDataService;
    @Mock ArchivePathResolver archivePaths;
    @Mock UsersFileLoader usersFileLoader;

    JiraToolboxMcpTools tools;

    @BeforeEach
    void setUp() {
        tools = new JiraToolboxMcpTools(codeReviewService, kanbanDataService, archivePaths, usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_returnsResultWithFilePaths() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice", "bob"));
        Path written = Path.of("/abs/archive/2026-04-30/code_review_2026-04-30.csv");
        when(codeReviewService.prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("alice", "bob")))
                .thenReturn(List.of(written));

        ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03", null);

        assertThat(result.reportType()).isEqualTo("code_review");
        assertThat(result.startDate()).isEqualTo("2025-10-01");
        assertThat(result.toDate()).isEqualTo("2026-03-03");
        assertThat(result.extraJql()).isNull();
        assertThat(result.files()).containsExactly(written.toString());
    }

    @Test
    void generateCodeReviewReport_rejectsInvalidStartDate() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("not-a-date", "2026-03-03", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("startDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("not-a-date");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_rejectsInvalidToDate() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2025-10-01", "bogus", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be ISO yyyy-MM-dd")
                .hasMessageContaining("bogus");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_rejectsInvertedRange() {
        assertThatThrownBy(() -> tools.generateCodeReviewReport("2026-03-03", "2025-10-01", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("toDate must be on or after startDate");
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void generateCodeReviewReport_wrapsNetworkErrorWithFortiClientHint() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice"));
        when(codeReviewService.prepareReport(any(), any(), any()))
                .thenThrow(new ResourceAccessException("I/O error on GET request: connection refused"));

        assertThatThrownBy(() -> tools.generateCodeReviewReport("2025-10-01", "2026-03-03", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FortiClient")
                .hasMessageContaining("connection refused")
                .hasCauseInstanceOf(ResourceAccessException.class);
    }

    @Test
    void generateKanbanReport_wrapsNetworkErrorWithFortiClientHint() {
        when(archivePaths.kanbanReportPath()).thenReturn("archive/jira_data_2026-04-30.json");
        when(kanbanDataService.getProjectData(any(), any(), any(), any()))
                .thenThrow(new ResourceAccessException("I/O error on GET request: timeout"));

        assertThatThrownBy(() -> tools.generateKanbanReport("2025-10-01", "2026-03-03", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FortiClient")
                .hasMessageContaining("timeout")
                .hasCauseInstanceOf(ResourceAccessException.class);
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

    @Test
    void generateCodeReviewReport_passesExplicitPath_whenUsersFileProvided() throws IOException {
        when(usersFileLoader.load(Path.of("/tmp/team.md"))).thenReturn(List.of("carol"));
        when(codeReviewService.prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("carol")))
                .thenReturn(List.of(Path.of("/abs/archive/x.csv")));

        ReportResult result = tools.generateCodeReviewReport("2025-10-01", "2026-03-03", "/tmp/team.md");

        assertThat(result.files()).containsExactly("/abs/archive/x.csv");
    }

    @Test
    void generateCodeReviewReport_passesNullPath_whenUsersFileBlank() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("dan"));
        when(codeReviewService.prepareReport(any(), any(), eq(List.of("dan"))))
                .thenReturn(List.of(Path.of("/abs/archive/y.csv")));

        tools.generateCodeReviewReport("2025-10-01", "2026-03-03", "   ");

        verify(usersFileLoader).load(isNull());
    }

    @Test
    void generateCodeReviewReport_passesNullPath_whenUsersFileNull() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("eve"));
        when(codeReviewService.prepareReport(any(), any(), eq(List.of("eve"))))
                .thenReturn(List.of(Path.of("/abs/archive/z.csv")));

        tools.generateCodeReviewReport("2025-10-01", "2026-03-03", null);

        verify(usersFileLoader).load(isNull());
    }
}
