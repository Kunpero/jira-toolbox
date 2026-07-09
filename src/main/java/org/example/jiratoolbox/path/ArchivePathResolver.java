package org.example.jiratoolbox.path;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Component
public class ArchivePathResolver {

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path archiveBase;
    private final Clock clock;

    public ArchivePathResolver(@Value("${jiraToolbox.archiveDir:archive}") String archiveDir,
                               Clock clock) {
        this.archiveBase = Path.of(archiveDir);
        this.clock = clock;
    }

    public Path archiveBase() {
        return archiveBase;
    }

    public String kanbanReportPath() {
        String stamp = LocalDateTime.now(clock).format(STAMP);
        return archiveBase.resolve("jira_data_" + stamp + ".json").toString();
    }
}
