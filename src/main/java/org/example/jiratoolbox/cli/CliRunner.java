package org.example.jiratoolbox.cli;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.example.jiratoolbox.service.KanbanDefaults;
import org.example.jiratoolbox.service.UsersFileLoader;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
@Profile("cli")
@RequiredArgsConstructor
@Slf4j
public class CliRunner implements CommandLineRunner {

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final KanbanDataService kanbanDataService;
    private final CodeReviewService codeReviewService;
    private final ArchivePathResolver archivePaths;
    private final UsersFileLoader usersFileLoader;

    @Override
    public void run(String... args) throws IOException {
        CliArguments cli;
        try {
            cli = CliArgumentParser.parse(args, DATE_FORMATTER);
        } catch (CliParsingException e) {
            log.error(e.getMessage());
            log.error(CliArgumentParser.usage());
            throw new IllegalArgumentException(e.getMessage(), e);
        }

        if (cli.type() == ExecutionType.REVIEW) {
            List<String> users = usersFileLoader.load(cli.usersFile());
            codeReviewService.prepareReport(cli.startDate(), cli.toDate(), users);
            return;
        }

        String filter = KanbanDefaults.BASE_FILTER;
        if (cli.excludeLabels() != null && !cli.excludeLabels().isBlank()) {
            filter = filter + " and " + cli.excludeLabels();
        }
        kanbanDataService.getProjectData(cli.startDate(), cli.toDate(), archivePaths.kanbanReportPath(), filter);
    }
}
