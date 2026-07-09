package org.example.jiratoolbox.service.dto.changelog;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * DTO representing the changelog object containing issue change history
 */
public class Changelog {
    
    @JsonProperty("startAt")
    private Integer startAt;
    
    @JsonProperty("maxResults")
    private Integer maxResults;
    
    @JsonProperty("total")
    private Integer total;
    
    @JsonProperty("histories")
    private List<ChangelogHistory> histories;
    
    // Default constructor
    public Changelog() {}
    
    // Constructor with required fields
    public Changelog(Integer startAt, Integer maxResults, Integer total, List<ChangelogHistory> histories) {
        this.startAt = startAt;
        this.maxResults = maxResults;
        this.total = total;
        this.histories = histories;
    }
    
    // Getters and Setters
    public Integer getStartAt() {
        return startAt;
    }
    
    public void setStartAt(Integer startAt) {
        this.startAt = startAt;
    }
    
    public Integer getMaxResults() {
        return maxResults;
    }
    
    public void setMaxResults(Integer maxResults) {
        this.maxResults = maxResults;
    }
    
    public Integer getTotal() {
        return total;
    }
    
    public void setTotal(Integer total) {
        this.total = total;
    }
    
    public List<ChangelogHistory> getHistories() {
        return histories;
    }
    
    public void setHistories(List<ChangelogHistory> histories) {
        this.histories = histories;
    }
    
    /**
     * Helper method to check if there are more changelog entries
     * @return true if there are more entries available
     */
    public boolean hasMoreEntries() {
        if (startAt == null || maxResults == null || total == null) {
            return false;
        }
        return (startAt + maxResults) < total;
    }
    
    /**
     * Helper method to get the next start index for pagination
     * @return next start index, or null if no more entries
     */
    public Integer getNextStartAt() {
        if (hasMoreEntries()) {
            return startAt + maxResults;
        }
        return null;
    }
    
    @Override
    public String toString() {
        return "Changelog{" +
                "startAt=" + startAt +
                ", maxResults=" + maxResults +
                ", total=" + total +
                ", histories=" + histories +
                '}';
    }
}
