package org.example.jiratoolbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.path.ArchivePathResolver;
import org.example.jiratoolbox.service.dto.PullRequestData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

@Slf4j
@Service
public class CodeReviewReportWriter {

    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private final Path baseDir;
    private final Clock clock;
    private final ObjectMapper mapper;

    @Autowired
    public CodeReviewReportWriter(ArchivePathResolver archivePaths, Clock clock) {
        this(archivePaths.archiveBase(), clock);
    }

    CodeReviewReportWriter(Path baseDir, Clock clock) {
        this.baseDir = baseDir;
        this.clock = clock;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    public List<Path> write(Map<String, List<PullRequestData>> reportData) throws IOException {
        String timestamp = LocalDateTime.now(clock).format(TIMESTAMP);
        Path runDir = baseDir.resolve(timestamp);
        Files.createDirectories(runDir);

        List<Path> written = new ArrayList<>();

        Path aggregateJson = runDir.resolve("code_review_" + timestamp + ".json");
        writeJson(aggregateJson, reportData);
        written.add(aggregateJson);
        log.info("Wrote code review report to {}", aggregateJson.toAbsolutePath());

        Path aggregateCsv = runDir.resolve("code_review_" + timestamp + ".csv");
        Files.writeString(aggregateCsv, renderCsv(reportData), StandardCharsets.UTF_8);
        written.add(aggregateCsv);
        log.info("Wrote code review CSV to {}", aggregateCsv.toAbsolutePath());

        for (Map.Entry<String, List<PullRequestData>> entry : reportData.entrySet()) {
            Path perUser = runDir.resolve("code_review_" + entry.getKey() + ".json");
            writeJson(perUser, Map.of(entry.getKey(), entry.getValue()));
            written.add(perUser);
            log.info("Wrote per-user code review report to {}", perUser.toAbsolutePath());
        }

        return written;
    }

    private String renderCsv(Map<String, List<PullRequestData>> reportData) {
        StringBuilder csv = new StringBuilder();
        csv.append("username,pullRequestCount,reviewedCount,approvedCount,commentsCount\n");
        for (Entry<String, List<PullRequestData>> entry : reportData.entrySet()) {
            List<PullRequestData> prs = entry.getValue();
            int pullRequestCount = prs.size();
            int reviewedCount = prs.stream().mapToInt(PullRequestData::getReviewedCount).sum();
            int approvedCount = prs.stream().mapToInt(PullRequestData::getApprovedCount).sum();
            int commentsCount = prs.stream().mapToInt(pr -> pr.getComments().size()).sum();
            csv.append(entry.getKey())
                    .append(",").append(pullRequestCount)
                    .append(",").append(reviewedCount)
                    .append(",").append(approvedCount)
                    .append(",").append(commentsCount)
                    .append("\n");
        }
        return csv.toString();
    }

    private void writeJson(Path path, Object value) throws IOException {
        Files.writeString(path, mapper.writeValueAsString(value), StandardCharsets.UTF_8);
    }
}
