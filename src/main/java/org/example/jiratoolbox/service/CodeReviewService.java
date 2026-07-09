package org.example.jiratoolbox.service;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.example.jiratoolbox.service.dto.PullRequestData;
import org.example.jiratoolbox.service.dto.report.BitbucketReportComment;
import org.example.jiratoolbox.service.dto.bitbucket.BitbucketActivity;
import org.example.jiratoolbox.service.dto.bitbucket.BitbucketComment;
import org.example.jiratoolbox.service.dto.bitbucket.BitbucketPageResponse;
import org.example.jiratoolbox.service.dto.bitbucket.BitbucketPullRequest;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@AllArgsConstructor
@Service
public class CodeReviewService {
    private final RemoteBitbucketService remoteBitbucketService;
    private final CodeReviewReportWriter reportWriter;

    private static final int PAGE_LIMIT = 100;

    @AllArgsConstructor
    @Getter
    public static class Pair<T1, T2>{
        private T1 first;
        private T2 second;
    }
    public List<Path> prepareReport(LocalDate startDate, LocalDate toDate, List<String> users) throws IOException {
        if (users == null || users.isEmpty()) {
            throw new IllegalArgumentException("users must not be empty");
        }

        List<Pair<String, String>> repositories = List.of(new Pair<>("RBS", "bnpl-service"), new Pair<>("SBRF", "sbrf-wheel"),
                new Pair<>("RBS3", "wheel"), new Pair<>("RBS3", "rbs-commons"), new Pair<>("SBRF", "sbrf-rbs-commons"),
                new Pair<>("SBRF", "sbrf-rbs2"));

        Map<String, List<PullRequestData>> map = new HashMap<>();

        long startMillis = startDate.atStartOfDay()
                .atZone(ZoneId.of("UTC"))
                .toInstant()
                .toEpochMilli();
        // Inclusive end of toDate: last instant of that calendar day in UTC (not 00:00).
        long endMillis = toDate.atTime(LocalTime.MAX)
                .atZone(ZoneId.of("UTC"))
                .toInstant()
                .toEpochMilli();

        for (Pair<String, String> entry : repositories) {
            List<BitbucketPullRequest> pullRequestsByAuthors = getPullRequestsByAuthors(entry.first, entry.second,
                    users);
            Map<BitbucketPullRequest, List<BitbucketActivity>> activitiesByDateRange = getActivitiesByDateRange(pullRequestsByAuthors,
                    startMillis,
                    endMillis);

            for (Map.Entry<BitbucketPullRequest, List<BitbucketActivity>> pullRequest : activitiesByDateRange.entrySet()) {
                for (String user : users) {
                    if (!pullRequest.getKey().getAuthor().getUser().getName().equals(user)) {
                        map.computeIfAbsent(user, k -> new ArrayList<>());
                        map.get(user).add(parseActivities(user, pullRequest.getKey().getTitle(), pullRequest.getValue()));
                    }
                }
            }
        }

        return reportWriter.write(map);
    }

    public PullRequestData parseActivities(String user, String title, List<BitbucketActivity> activities) {
        PullRequestData pullRequestData = new PullRequestData();
        pullRequestData.setTitle(title);
        for (BitbucketActivity activity : activities) {
            if (!activity.getUser().getName().equals(user)) {
                continue;
            }
            if (activity.getAction().equals("COMMENTED")) {
                pullRequestData.getComments().add(convertToReportComment(activity.getComment()));
            }
            if (activity.getAction().equals("APPROVED")) {
                pullRequestData.setApprovedCount(pullRequestData.getApprovedCount() + 1);
            }
            if (activity.getAction().equals("REVIEWED")) {
                pullRequestData.setReviewedCount(pullRequestData.getReviewedCount() + 1);
            }
            if (activity.getAction().equals("UNAPPROVED")) {
                pullRequestData.setUnapprovedCount(pullRequestData.getUnapprovedCount() + 1);
            }
        }
        return pullRequestData;
    }

    /**
     * Fetches pull requests for a repository filtered by authors and date range.
     *
     * @param projectKey     the Bitbucket project key
     * @param repositorySlug the repository slug
     * @param authors        list of author names to filter by
     * @return list of filtered pull requests
     */
    public List<BitbucketPullRequest> getPullRequestsByAuthors(
            String projectKey,
            String repositorySlug,
            List<String> authors) {

        // Fetch all pull requests using pagination
        List<BitbucketPullRequest> allPullRequests = fetchAllPullRequests(projectKey, repositorySlug);

        log.info("Fetched {} pull requests from {}/{}", allPullRequests.size(), projectKey, repositorySlug);

        long oneYearAgoMillis = Instant.now().minus(180, ChronoUnit.DAYS).toEpochMilli();

        // Convert authors list to a Set for efficient lookup
        Set<String> authorNamesSet = authors.stream()
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        // Filter pull requests
        List<BitbucketPullRequest> filteredPullRequests = allPullRequests.stream()
                // Filter by date: not older than one year
                .filter(pr -> pr.getCreatedDate() != null && pr.getCreatedDate() >= oneYearAgoMillis)
//                // Filter by date range (startDate and endDate)
//                .filter(pr -> isWithinDateRange(pr.getCreatedDate(), startDate, endDate))
                // Filter by authors
                .filter(pr -> isAuthorMatch(pr, authorNamesSet))
                .collect(Collectors.toList());

        log.info("Filtered to {} pull requests matching criteria", filteredPullRequests.size());

        return filteredPullRequests;
    }

    /**
     * Fetches activities for each pull request and filters them by date range.
     *
     * @param pullRequests list of pull requests to fetch activities for
     * @param startDate    start date filter (epoch milliseconds)
     * @param endDate      end date filter (epoch milliseconds)
     * @return map of pull requests to their filtered activities
     */
    public Map<BitbucketPullRequest, List<BitbucketActivity>> getActivitiesByDateRange(
            List<BitbucketPullRequest> pullRequests,
            Long startDate,
            Long endDate) {

        Map<BitbucketPullRequest, List<BitbucketActivity>> result = new HashMap<>();

        for (BitbucketPullRequest pullRequest : pullRequests) {
            // Extract project key and repository slug from the pull request
            String projectKey = pullRequest.getToRef().getRepository().getProject().getKey();
            String repositorySlug = pullRequest.getToRef().getRepository().getSlug();
            Long pullRequestId = pullRequest.getId();

            // Fetch all activities for this pull request
            List<BitbucketActivity> allActivities = fetchAllActivities(projectKey, repositorySlug, pullRequestId);

            log.debug("Fetched {} activities for PR #{}", allActivities.size(), pullRequestId);

            // Filter activities by date range (between startDate and endDate)
            List<BitbucketActivity> filteredActivities = allActivities.stream()
                    .filter(activity -> isActivityWithinDateRange(activity.getCreatedDate(), startDate, endDate))
                    .collect(Collectors.toList());

            log.debug("Filtered to {} activities for PR #{}", filteredActivities.size(), pullRequestId);

            // Only add to result if there are activities
            if (!filteredActivities.isEmpty()) {
                result.put(pullRequest, filteredActivities);
            }
        }

        log.info("Processed activities for {} pull requests, {} have activities in date range",
                pullRequests.size(), result.size());

        return result;
    }

    /**
     * Fetches all activities for a pull request using pagination.
     */
    private List<BitbucketActivity> fetchAllActivities(String projectKey, String repositorySlug, Long pullRequestId) {
        List<BitbucketActivity> allActivities = new ArrayList<>();
        Integer start = 0;
        boolean isLastPage = false;

        while (!isLastPage) {
            BitbucketPageResponse<BitbucketActivity> response = remoteBitbucketService.getPullRequestActivities(
                    projectKey,
                    repositorySlug,
                    pullRequestId,
                    start,
                    PAGE_LIMIT
            );

            if (response != null && response.getValues() != null) {
                allActivities.addAll(response.getValues());
                isLastPage = Boolean.TRUE.equals(response.getIsLastPage());
                start = response.getNextPageStart();
            } else {
                isLastPage = true;
            }
        }

        return allActivities;
    }

    /**
     * Checks if the activity date is within the specified date range.
     */
    private boolean isActivityWithinDateRange(Long activityDate, Long startDate, Long endDate) {
        if (activityDate == null) {
            return false;
        }
        if (startDate != null && activityDate < startDate) {
            return false;
        }
        if (endDate != null && activityDate > endDate) {
            return false;
        }
        return true;
    }

    /**
     * Fetches all pull requests from a repository using pagination.
     */
    private List<BitbucketPullRequest> fetchAllPullRequests(String projectKey, String repositorySlug) {
        List<BitbucketPullRequest> allPullRequests = new ArrayList<>();
        Integer start = 0;
        boolean isLastPage = false;

        while (!isLastPage) {
            BitbucketPageResponse<BitbucketPullRequest> response = remoteBitbucketService.getPullRequests(
                    projectKey,
                    repositorySlug,
                    "ALL",  // state: ALL to get all PRs regardless of state
                    null,   // direction
                    "NEWEST", // order: newest first
                    start,
                    PAGE_LIMIT
            );

            if (response != null && response.getValues() != null) {
                allPullRequests.addAll(response.getValues());
                isLastPage = Boolean.TRUE.equals(response.getIsLastPage());
                start = response.getNextPageStart();
            } else {
                isLastPage = true;
            }

            log.debug("Fetched page with start={}, collected {} PRs so far", start, allPullRequests.size());
        }

        return allPullRequests;
    }

    /**
     * Checks if the pull request author's name matches any of the specified authors.
     */
    private boolean isAuthorMatch(BitbucketPullRequest pullRequest, Set<String> authorNames) {
        if (pullRequest.getAuthor() == null ||
                pullRequest.getAuthor().getUser() == null ||
                pullRequest.getAuthor().getUser().getName() == null) {
            return false;
        }

        String prAuthorName = pullRequest.getAuthor().getUser().getName().toLowerCase();
        return authorNames.contains(prAuthorName);
    }

    /**
     * Converts BitbucketComment to BitbucketReportComment.
     */
    private BitbucketReportComment convertToReportComment(BitbucketComment comment) {
        if (comment == null) {
            return null;
        }

        List<BitbucketReportComment> nestedComments = null;
        if (comment.getComments() != null && !comment.getComments().isEmpty()) {
            nestedComments = comment.getComments().stream()
                    .map(this::convertToReportComment)
                    .collect(Collectors.toList());
        }

        return new BitbucketReportComment()
                .setAuthor(comment.getAuthor().getName())
                .setText(comment.getText())
                .setCreatedDate(comment.getCreatedDate())
                .setUpdatedDate(comment.getUpdatedDate())
                .setComments(nestedComments);
    }
}
