package org.example.jiratoolbox.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.config.JiraProperties;
import org.example.jiratoolbox.service.dto.JiraSearchResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Slf4j
@Service
@RequiredArgsConstructor
public class RemoteJiraService {
    private static final String SEARCH_PATH = "/rest/api/2/search";

    private final RestTemplate restTemplate;
    private final JiraProperties jiraProperties;

    public JiraSearchResponse search(LocalDate fromDate, LocalDate toDate, String filter) {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy/MM/dd");
        String formattedFromDate = fromDate.format(formatter);
        String formattedToDate = toDate.format(formatter);

        String jql = String.format(
                filter + " and createdDate >= '%s' and createdDate <= '%s'", formattedFromDate, formattedToDate);

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(jiraProperties.getBaseUrl() + SEARCH_PATH)
                .queryParam("jql", jql)
                .queryParam("expand", "changelog")
                .queryParam("fields", "key, changelog, customfield_10022, issuetype")
                .queryParam("maxResults", "1000");

        ResponseEntity<JiraSearchResponse> response = restTemplate.getForEntity(
                builder.build().encode().toUri(),
                JiraSearchResponse.class);

        if (response.getStatusCode().is2xxSuccessful()) {
            log.debug("Response: {}", response.getBody());
        } else {
            throw new RuntimeException("Failed to fetch JIRA statistics. Status code: " + response.getStatusCode());
        }

        return response.getBody();
    }
}
