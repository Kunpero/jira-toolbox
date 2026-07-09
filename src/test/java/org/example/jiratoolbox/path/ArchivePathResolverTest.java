package org.example.jiratoolbox.path;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class ArchivePathResolverTest {

    private final Clock fixedClock = Clock.fixed(
            Instant.parse("2026-04-30T09:15:30Z"),
            ZoneOffset.UTC);

    @Test
    void archiveBaseReturnsConfiguredDirectory() {
        ArchivePathResolver resolver = new ArchivePathResolver("custom-archive", fixedClock);

        assertThat(resolver.archiveBase()).isEqualTo(Path.of("custom-archive"));
    }

    @Test
    void kanbanReportPathBuildsTimestampedJsonUnderArchive() {
        ArchivePathResolver resolver = new ArchivePathResolver("archive", fixedClock);

        String path = resolver.kanbanReportPath();

        assertThat(path).isEqualTo(Path.of("archive", "jira_data_2026-04-30_09-15-30.json").toString());
    }
}
