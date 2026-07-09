package org.example.jiratoolbox.service.dto.changelog;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Utility class providing helper methods for changelog operations
 */
public class ChangelogUtils {
    
    /**
     * Find all status changes in a changelog
     * @param changelog the changelog to search
     * @return list of changelog items that represent status changes
     */
    public static List<ChangelogItem> findStatusChanges(Changelog changelog) {
        if (changelog == null || changelog.getHistories() == null) {
            return List.of();
        }
        
        return changelog.getHistories().stream()
                .flatMap(history -> history.getItems().stream())
                .filter(item -> "status".equals(item.getField()))
                .collect(Collectors.toList());
    }
    
    /**
     * Find all changes for a specific field
     * @param changelog the changelog to search
     * @param fieldName the field name to search for
     * @return list of changelog items for the specified field
     */
    public static List<ChangelogItem> findFieldChanges(Changelog changelog, String fieldName) {
        if (changelog == null || changelog.getHistories() == null || fieldName == null) {
            return List.of();
        }
        
        return changelog.getHistories().stream()
                .flatMap(history -> history.getItems().stream())
                .filter(item -> fieldName.equals(item.getField()))
                .collect(Collectors.toList());
    }
    
    /**
     * Find all changes within a date range
     * @param changelog the changelog to search
     * @param startDate start of the date range (inclusive)
     * @param endDate end of the date range (inclusive)
     * @return list of changelog histories within the date range
     */
    public static List<ChangelogHistory> findChangesInDateRange(Changelog changelog, 
                                                               LocalDateTime startDate, 
                                                               LocalDateTime endDate) {
        if (changelog == null || changelog.getHistories() == null || 
            startDate == null || endDate == null) {
            return List.of();
        }
        
        return changelog.getHistories().stream()
                .filter(history -> {
                    LocalDateTime created = history.getCreated();
                    return created != null && 
                           !created.isBefore(startDate) && 
                           !created.isAfter(endDate);
                })
                .collect(Collectors.toList());
    }
    
    /**
     * Find all changes by a specific author
     * @param changelog the changelog to search
     * @param accountId the account ID of the author
     * @return list of changelog histories by the specified author
     */
    public static List<ChangelogHistory> findChangesByAuthor(Changelog changelog, String accountId) {
        if (changelog == null || changelog.getHistories() == null || accountId == null) {
            return List.of();
        }
        
        return changelog.getHistories().stream()
                .filter(history -> history.getAuthor() != null && 
                                 accountId.equals(history.getAuthor().getAccountId()))
                .collect(Collectors.toList());
    }
    
    /**
     * Get the most recent status change
     * @param changelog the changelog to search
     * @return the most recent status change item, or null if none found
     */
    public static ChangelogItem getMostRecentStatusChange(Changelog changelog) {
        if (changelog == null || changelog.getHistories() == null) {
            return null;
        }
        
        // Find the history entry with the most recent created date
        ChangelogHistory mostRecentHistory = changelog.getHistories().stream()
                .filter(history -> history.getItems().stream()
                        .anyMatch(item -> "status".equals(item.getField())))
                .max((h1, h2) -> {
                    LocalDateTime d1 = h1.getCreated();
                    LocalDateTime d2 = h2.getCreated();
                    if (d1 == null && d2 == null) return 0;
                    if (d1 == null) return -1;
                    if (d2 == null) return 1;
                    return d1.compareTo(d2);
                })
                .orElse(null);
        
        if (mostRecentHistory == null) {
            return null;
        }
        
        // Get the status change item from the most recent history
        return mostRecentHistory.getItems().stream()
                .filter(item -> "status".equals(item.getField()))
                .findFirst()
                .orElse(null);
    }
    
    /**
     * Check if a changelog has any changes
     * @param changelog the changelog to check
     * @return true if the changelog has changes, false otherwise
     */
    public static boolean hasChanges(Changelog changelog) {
        return changelog != null && 
               changelog.getHistories() != null && 
               !changelog.getHistories().isEmpty();
    }
}
