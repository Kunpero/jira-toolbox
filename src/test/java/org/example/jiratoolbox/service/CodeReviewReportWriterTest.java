package org.example.jiratoolbox.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.example.jiratoolbox.service.dto.PullRequestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CodeReviewReportWriterTest {

    @TempDir
    Path baseDir;

    private final Clock fixedClock = Clock.fixed(
            Instant.parse("2026-04-17T14:30:00Z"),
            ZoneOffset.UTC);
    private final ObjectMapper readMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void writesAggregateJsonInTimestampedRunDirectory() throws IOException {
        CodeReviewReportWriter writer = new CodeReviewReportWriter(baseDir, fixedClock);
        PullRequestData kulichPr = new PullRequestData().setTitle("Add feature X").setReviewedCount(1);
        Map<String, List<PullRequestData>> report = Map.of("kulich", List.of(kulichPr));

        List<Path> written = writer.write(report);

        Path runDir = baseDir.resolve("2026-04-17_14-30-00");
        Path aggregateJson = runDir.resolve("code_review_2026-04-17_14-30-00.json");
        Path aggregateCsv = runDir.resolve("code_review_2026-04-17_14-30-00.csv");
        Path perUser = runDir.resolve("code_review_kulich.json");
        assertThat(written).containsExactlyInAnyOrder(aggregateJson, aggregateCsv, perUser);

        assertThat(runDir).isDirectory();
        assertThat(aggregateJson).isRegularFile();

        Map<String, List<PullRequestData>> roundTripped = readMapper.readValue(
                Files.readString(aggregateJson),
                new TypeReference<>() {});
        assertThat(roundTripped).containsOnlyKeys("kulich");
        assertThat(roundTripped.get("kulich")).hasSize(1);
        assertThat(roundTripped.get("kulich").get(0).getTitle()).isEqualTo("Add feature X");
        assertThat(roundTripped.get("kulich").get(0).getReviewedCount()).isEqualTo(1);
    }

    @Test
    void writesAggregateCsvWithPerUserRows() throws IOException {
        CodeReviewReportWriter writer = new CodeReviewReportWriter(baseDir, fixedClock);

        PullRequestData kulichPr1 = new PullRequestData()
                .setTitle("PR 1").setReviewedCount(1).setApprovedCount(1);
        kulichPr1.getComments().add(new org.example.jiratoolbox.service.dto.report.BitbucketReportComment());
        kulichPr1.getComments().add(new org.example.jiratoolbox.service.dto.report.BitbucketReportComment());
        PullRequestData kulichPr2 = new PullRequestData()
                .setTitle("PR 2").setReviewedCount(1).setApprovedCount(0);
        PullRequestData osokinPr = new PullRequestData()
                .setTitle("PR 3").setReviewedCount(2).setApprovedCount(2);
        osokinPr.getComments().add(new org.example.jiratoolbox.service.dto.report.BitbucketReportComment());

        Map<String, List<PullRequestData>> report = Map.of(
                "kulich", List.of(kulichPr1, kulichPr2),
                "e.osokin", List.of(osokinPr));

        List<Path> written = writer.write(report);

        Path runDir = baseDir.resolve("2026-04-17_14-30-00");
        Path aggregateJson = runDir.resolve("code_review_2026-04-17_14-30-00.json");
        Path aggregateCsv = runDir.resolve("code_review_2026-04-17_14-30-00.csv");
        Path kulichJson = runDir.resolve("code_review_kulich.json");
        Path osokinJson = runDir.resolve("code_review_e.osokin.json");
        assertThat(written).containsExactlyInAnyOrder(aggregateJson, aggregateCsv, kulichJson, osokinJson);

        assertThat(aggregateCsv).isRegularFile();

        List<String> lines = Files.readAllLines(aggregateCsv);
        assertThat(lines.get(0)).isEqualTo("username,pullRequestCount,reviewedCount,approvedCount,commentsCount");
        assertThat(lines).contains("kulich,2,2,1,2", "e.osokin,1,2,2,1");
        assertThat(lines).hasSize(3);
    }

    @Test
    void writesOnePerUserJsonWithSingleEntryMap() throws IOException {
        CodeReviewReportWriter writer = new CodeReviewReportWriter(baseDir, fixedClock);

        PullRequestData kulichPr = new PullRequestData().setTitle("K PR").setApprovedCount(3);
        PullRequestData osokinPr = new PullRequestData().setTitle("O PR").setReviewedCount(1);
        Map<String, List<PullRequestData>> report = Map.of(
                "kulich", List.of(kulichPr),
                "e.osokin", List.of(osokinPr));

        List<Path> written = writer.write(report);

        Path runDir = baseDir.resolve("2026-04-17_14-30-00");
        Path aggregateJson = runDir.resolve("code_review_2026-04-17_14-30-00.json");
        Path aggregateCsv = runDir.resolve("code_review_2026-04-17_14-30-00.csv");
        Path kulichFile = runDir.resolve("code_review_kulich.json");
        Path osokinFile = runDir.resolve("code_review_e.osokin.json");
        assertThat(written).containsExactlyInAnyOrder(aggregateJson, aggregateCsv, kulichFile, osokinFile);

        assertThat(kulichFile).isRegularFile();
        assertThat(osokinFile).isRegularFile();

        Map<String, List<PullRequestData>> kulichMap = readMapper.readValue(
                Files.readString(kulichFile),
                new TypeReference<>() {});
        assertThat(kulichMap).containsOnlyKeys("kulich");
        assertThat(kulichMap.get("kulich")).hasSize(1);
        assertThat(kulichMap.get("kulich").get(0).getApprovedCount()).isEqualTo(3);

        Map<String, List<PullRequestData>> osokinMap = readMapper.readValue(
                Files.readString(osokinFile),
                new TypeReference<>() {});
        assertThat(osokinMap).containsOnlyKeys("e.osokin");
        assertThat(osokinMap.get("e.osokin").get(0).getReviewedCount()).isEqualTo(1);
    }

    @Test
    void emptyMapWritesOnlyHeaderCsvAndEmptyAggregateJson() throws IOException {
        CodeReviewReportWriter writer = new CodeReviewReportWriter(baseDir, fixedClock);

        List<Path> written = writer.write(Map.of());

        Path runDir = baseDir.resolve("2026-04-17_14-30-00");
        Path aggregateJson = runDir.resolve("code_review_2026-04-17_14-30-00.json");
        Path aggregateCsv = runDir.resolve("code_review_2026-04-17_14-30-00.csv");
        assertThat(written).containsExactlyInAnyOrder(aggregateJson, aggregateCsv);

        assertThat(runDir).isDirectory();
        assertThat(Files.readString(aggregateJson).trim()).isEqualTo("{ }");
        assertThat(Files.readString(aggregateCsv))
                .isEqualTo("username,pullRequestCount,reviewedCount,approvedCount,commentsCount\n");

        try (var stream = Files.list(runDir)) {
            assertThat(stream.map(p -> p.getFileName().toString()))
                    .containsExactlyInAnyOrder(
                            "code_review_2026-04-17_14-30-00.json",
                            "code_review_2026-04-17_14-30-00.csv");
        }
    }
}
