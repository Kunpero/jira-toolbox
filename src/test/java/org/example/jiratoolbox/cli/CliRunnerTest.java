package org.example.jiratoolbox.cli;

import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CliRunnerTest {

    private static final String KANBAN_PATH = "archive/jira_data_test.json";

    @Mock
    private KanbanDataService kanbanDataService;

    @Mock
    private CodeReviewService codeReviewService;

    @Mock
    private ArchivePathResolver archivePaths;

    @Mock
    private UsersFileLoader usersFileLoader;

    @Test
    void reviewLoadsUsersFromDefaultAndRoutesToCodeReviewService() throws IOException {
        when(usersFileLoader.load(isNull())).thenReturn(List.of("alice", "bob"));
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03");

        verify(codeReviewService).prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("alice", "bob"));
        verifyNoInteractions(kanbanDataService);
    }

    @Test
    void kanbanWithoutExcludeLabelsUsesBaseFilterOnly() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03");

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq(KANBAN_PATH),
                eq(KanbanDefaults.BASE_FILTER));
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void kanbanWithExcludeLabelsAppendsToFilter() throws IOException {
        when(archivePaths.kanbanReportPath()).thenReturn(KANBAN_PATH);
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);
        String exclude = "(labels not in (new_developer,outlier) or labels is empty)";

        runner.run(
                "--type", "kanban",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--excludeLabels", exclude);

        verify(kanbanDataService).getProjectData(
                eq(LocalDate.of(2025, 10, 1)),
                eq(LocalDate.of(2026, 3, 3)),
                eq(KANBAN_PATH),
                eq(KanbanDefaults.BASE_FILTER + " and " + exclude));
        verifyNoInteractions(codeReviewService);
        verifyNoInteractions(usersFileLoader);
    }

    @Test
    void reviewWithUsersFileFlagPassesParsedPathToLoader() throws IOException {
        when(usersFileLoader.load(Path.of("/tmp/team.md"))).thenReturn(List.of("carol"));
        CliRunner runner = new CliRunner(kanbanDataService, codeReviewService, archivePaths, usersFileLoader);

        runner.run(
                "--type", "review",
                "--startDate", "2025-10-01",
                "--toDate", "2026-03-03",
                "--usersFile", "/tmp/team.md");

        verify(codeReviewService).prepareReport(
                LocalDate.of(2025, 10, 1),
                LocalDate.of(2026, 3, 3),
                List.of("carol"));
    }
}
