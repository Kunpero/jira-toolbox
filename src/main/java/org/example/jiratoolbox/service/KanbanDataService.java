package org.example.jiratoolbox.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.service.dto.JiraIssue;
import org.example.jiratoolbox.service.dto.JiraSearchResponse;
import org.example.jiratoolbox.service.dto.changelog.ChangelogHistory;
import org.example.jiratoolbox.service.dto.changelog.ChangelogItem;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@AllArgsConstructor
public class KanbanDataService {
    private final RemoteJiraService remoteJiraService;


    @SneakyThrows
    public List<Path> getProjectData(LocalDate fromDate, LocalDate toDate, String jsonFilePath, String filter) {
        JiraSearchResponse testedIssuesOnStartDate = remoteJiraService.search(fromDate, toDate, filter);
        Map<String, Object> root = new HashMap<>();
        List<Map<String, Object>> issuesArray = new ArrayList<>();

        for (JiraIssue issue : testedIssuesOnStartDate.getIssues()) {
            List<StatusTransition> transitions = extractStatusChanges(issue.getChangelog());
            if (transitions.isEmpty()) {
                log.warn("No status transitions found for issue: {}", issue.getKey());
                return List.of();
            }

            transitions.sort(Comparator.comparing(StatusTransition::getTimestamp));
            issuesArray.add(buildIssueTransitionsJson(issue));
        }
        root.put("issues", issuesArray);
        ObjectMapper mapper = new ObjectMapper();
        String json = mapper.writeValueAsString(root);
        if (jsonFilePath != null && !jsonFilePath.isBlank()) {
            Path path = Path.of(jsonFilePath);
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            Files.writeString(path, json, StandardCharsets.UTF_8);
            log.info("Wrote issue transitions JSON to {}", path.toAbsolutePath());
            return List.of(path);
        }
        return List.of();
    }

    private List<StatusTransition> extractStatusChanges(org.example.jiratoolbox.service.dto.changelog.Changelog changelog) {
        List<StatusTransition> transitions = new ArrayList<>();

        for (ChangelogHistory history : changelog.getHistories()) {
            LocalDateTime timestamp = history.getCreated();
            if (timestamp == null) {
                log.debug("Skipping history entry with null timestamp: {}", history.getCreated());
                continue;
            }

            for (ChangelogItem item : history.getItems()) {
                if ("status".equals(item.getField()) && !"Closed".equals(item.getToString())
                        && !"Deployed".equals(item.getToString())) {
                    String fromStatus = item.getFromString();
                    String toStatus = item.getToString();

                    log.debug("Found status transition: {} -> {} at {}", fromStatus, toStatus, timestamp);

                    if (fromStatus != null && toStatus != null) {
                        transitions.add(new StatusTransition(fromStatus, toStatus, timestamp));
                    }
                }
            }
        }

        log.debug("Extracted {} status transitions", transitions.size());
        return transitions;
    }

    private Map<String, Object> buildIssueTransitionsJson(JiraIssue issue) {
        List<StatusTransition> transitions = extractStatusChanges(issue.getChangelog());
        transitions.sort(Comparator.comparing(StatusTransition::getTimestamp));

        List<Map<String, Object>> transitionObjects = new ArrayList<>();
        for (StatusTransition t : transitions) {
            Map<String, Object> tObj = new HashMap<>();
            if (t.getFromStatus() != null) {
                tObj.put("fromStatus", t.getFromStatus());
            }
            tObj.put("toStatus", t.getToStatus());
            tObj.put("timestamp", t.getTimestamp().toString());
            transitionObjects.add(tObj);
        }

        Map<String, Object> issueObj = new HashMap<>();
        issueObj.put("issueKey", issue.getKey());
        issueObj.put("issueType", issue.getFields().getIssuetype() != null ? issue.getFields().getIssuetype().getName() : null);
        issueObj.put("storyPoints", issue.getFields() != null ? issue.getFields().getStoryPoints() : null);
        issueObj.put("transitions", transitionObjects);

        return issueObj;
    }


    private static class StatusTransition {
        private final String fromStatus;
        private final String toStatus;
        private final LocalDateTime timestamp;

        public StatusTransition(String fromStatus, String toStatus, LocalDateTime timestamp) {
            this.fromStatus = fromStatus;
            this.toStatus = toStatus;
            this.timestamp = timestamp;
        }

        public String getFromStatus() {
            return fromStatus;
        }

        public String getToStatus() {
            return toStatus;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }
    }
}
