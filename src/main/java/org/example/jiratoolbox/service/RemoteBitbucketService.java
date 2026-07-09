package org.example.jiratoolbox.service;

import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.service.dto.bitbucket.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Slf4j
@Service
public class RemoteBitbucketService {

    private final RestTemplate restTemplate;
    private final String baseUrl;
    private final String token;

    public RemoteBitbucketService(
            RestTemplate restTemplate,
            @Value("${bitbucket.base-url}") String baseUrl,
            @Value("${bitbucket.token}") String token) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        this.token = token;
    }

    // ==================== Pull Request Operations ====================

    /**
     * Get pull requests for a repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests
     */
    public BitbucketPageResponse<BitbucketPullRequest> getPullRequests(
            String projectKey,
            String repositorySlug,
            String state,
            String direction,
            String order,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug, "pull-requests");

        if (state != null) builder.queryParam("state", state);
        if (direction != null) builder.queryParam("direction", direction);
        if (order != null) builder.queryParam("order", order);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketPullRequest>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get a single pull request
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}
     */
    public BitbucketPullRequest getPullRequest(String projectKey, String repositorySlug, Long pullRequestId) {
        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s/pull-requests/%d",
                baseUrl, projectKey, repositorySlug, pullRequestId);

        ResponseEntity<BitbucketPullRequest> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketPullRequest.class);

        return handleResponse(response);
    }

    /**
     * Get pull request activity
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/activities
     */
    public BitbucketPageResponse<BitbucketActivity> getPullRequestActivities(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId), "activities");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketActivity>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get pull request commits
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/commits
     */
    public BitbucketPageResponse<BitbucketCommit> getPullRequestCommits(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId), "commits");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketCommit>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get pull request changes
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/changes
     */
    public BitbucketPageResponse<BitbucketChange> getPullRequestChanges(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId), "changes");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketChange>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get pull request participants
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/participants
     */
    public BitbucketPageResponse<BitbucketParticipant> getPullRequestParticipants(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId), "participants");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketParticipant>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    // ==================== Pull Request Comment Operations ====================

    /**
     * Add a comment to a pull request
     * POST /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/comments
     */
    public BitbucketComment addPullRequestComment(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            AddCommentRequest request) {

        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s/pull-requests/%d/comments",
                baseUrl, projectKey, repositorySlug, pullRequestId);

        HttpEntity<AddCommentRequest> entity = new HttpEntity<>(request, createHeaders());

        ResponseEntity<BitbucketComment> response = restTemplate.exchange(
                url,
                HttpMethod.POST,
                entity,
                BitbucketComment.class);

        return handleResponse(response);
    }

    /**
     * Get a pull request comment
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/comments/{commentId}
     */
    public BitbucketComment getPullRequestComment(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Long commentId) {

        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s/pull-requests/%d/comments/%d",
                baseUrl, projectKey, repositorySlug, pullRequestId, commentId);

        ResponseEntity<BitbucketComment> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketComment.class);

        return handleResponse(response);
    }

    // ==================== Commit Operations ====================

    /**
     * Get commits for a repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/commits
     */
    public BitbucketPageResponse<BitbucketCommit> getCommits(
            String projectKey,
            String repositorySlug,
            String since,
            String until,
            String path,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug, "commits");

        if (since != null) builder.queryParam("since", since);
        if (until != null) builder.queryParam("until", until);
        if (path != null) builder.queryParam("path", path);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketCommit>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get a single commit
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/commits/{commitId}
     */
    public BitbucketCommit getCommit(String projectKey, String repositorySlug, String commitId) {
        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s/commits/%s",
                baseUrl, projectKey, repositorySlug, commitId);

        ResponseEntity<BitbucketCommit> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketCommit.class);

        return handleResponse(response);
    }

    /**
     * Get changes in a commit
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/commits/{commitId}/changes
     */
    public BitbucketPageResponse<BitbucketChange> getCommitChanges(
            String projectKey,
            String repositorySlug,
            String commitId,
            String since,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "commits", commitId, "changes");

        if (since != null) builder.queryParam("since", since);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketChange>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    // ==================== Branch Operations ====================

    /**
     * Get branches for a repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/branches
     */
    public BitbucketPageResponse<BitbucketBranch> getBranches(
            String projectKey,
            String repositorySlug,
            String filterText,
            String orderBy,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug, "branches");

        if (filterText != null) builder.queryParam("filterText", filterText);
        if (orderBy != null) builder.queryParam("orderBy", orderBy);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketBranch>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get the default branch for a repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/default-branch
     */
    public BitbucketBranch getDefaultBranch(String projectKey, String repositorySlug) {
        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s/default-branch",
                baseUrl, projectKey, repositorySlug);

        ResponseEntity<BitbucketBranch> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketBranch.class);

        return handleResponse(response);
    }

    // ==================== Repository Operations ====================

    /**
     * Get repositories for a project
     * GET /rest/api/latest/projects/{projectKey}/repos
     */
    public BitbucketPageResponse<BitbucketRepository> getRepositories(
            String projectKey,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketRepository>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get a single repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}
     */
    public BitbucketRepository getRepository(String projectKey, String repositorySlug) {
        String url = String.format("%s/rest/api/latest/projects/%s/repos/%s",
                baseUrl, projectKey, repositorySlug);

        ResponseEntity<BitbucketRepository> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketRepository.class);

        return handleResponse(response);
    }

    // ==================== Project Operations ====================

    /**
     * Get all projects
     * GET /rest/api/latest/projects
     */
    public BitbucketPageResponse<BitbucketProject> getProjects(Integer start, Integer limit) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects");

        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketProject>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get a single project
     * GET /rest/api/latest/projects/{projectKey}
     */
    public BitbucketProject getProject(String projectKey) {
        String url = String.format("%s/rest/api/latest/projects/%s", baseUrl, projectKey);

        ResponseEntity<BitbucketProject> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketProject.class);

        return handleResponse(response);
    }

    // ==================== User Operations ====================

    /**
     * Get users
     * GET /rest/api/latest/users
     */
    public BitbucketPageResponse<BitbucketUser> getUsers(String filter, Integer start, Integer limit) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "users");

        if (filter != null) builder.queryParam("filter", filter);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketUser>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Get a single user
     * GET /rest/api/latest/users/{userSlug}
     */
    public BitbucketUser getUser(String userSlug) {
        String url = String.format("%s/rest/api/latest/users/%s", baseUrl, userSlug);

        ResponseEntity<BitbucketUser> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                BitbucketUser.class);

        return handleResponse(response);
    }

    // ==================== Tag Operations ====================

    /**
     * Get tags for a repository
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/tags
     */
    public BitbucketPageResponse<BitbucketTag> getTags(
            String projectKey,
            String repositorySlug,
            String filterText,
            String orderBy,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug, "tags");

        if (filterText != null) builder.queryParam("filterText", filterText);
        if (orderBy != null) builder.queryParam("orderBy", orderBy);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketTag>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    // ==================== Diff Operations ====================

    /**
     * Get diff for a pull request
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}/diff
     */
    public BitbucketPageResponse<BitbucketDiff> getPullRequestDiff(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer contextLines,
            Integer start,
            Integer limit) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId), "diff");

        if (contextLines != null) builder.queryParam("contextLines", contextLines);
        if (start != null) builder.queryParam("start", start);
        if (limit != null) builder.queryParam("limit", limit);

        ResponseEntity<BitbucketPageResponse<BitbucketDiff>> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(createHeaders()),
                new ParameterizedTypeReference<>() {});

        return handleResponse(response);
    }

    /**
     * Stream raw diff for a pull request
     * GET /rest/api/latest/projects/{projectKey}/repos/{repositorySlug}/pull-requests/{pullRequestId}.diff
     */
    public String getPullRequestRawDiff(
            String projectKey,
            String repositorySlug,
            Long pullRequestId,
            Integer contextLines) {

        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(baseUrl)
                .pathSegment("rest", "api", "latest", "projects", projectKey, "repos", repositorySlug,
                        "pull-requests", String.valueOf(pullRequestId) + ".diff");

        if (contextLines != null) builder.queryParam("contextLines", contextLines);

        HttpHeaders headers = createHeaders();
        headers.set(HttpHeaders.ACCEPT, "text/plain");

        ResponseEntity<String> response = restTemplate.exchange(
                builder.build().encode().toUri(),
                HttpMethod.GET,
                new HttpEntity<>(headers),
                String.class);

        return handleResponse(response);
    }

    // ==================== Helper Methods ====================

    private HttpHeaders createHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

        String authHeader = "Bearer " + token;
        headers.set(HttpHeaders.AUTHORIZATION, authHeader);

        return headers;
    }

    private <T> T handleResponse(ResponseEntity<T> response) {
        if (response.getStatusCode().is2xxSuccessful()) {
            return response.getBody();
        } else {
            throw new RuntimeException("Bitbucket API request failed. Status code: " + response.getStatusCode());
        }
    }
}
