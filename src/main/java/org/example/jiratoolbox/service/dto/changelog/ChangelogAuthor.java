package org.example.jiratoolbox.service.dto.changelog;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * DTO representing the author of a changelog entry
 */
public class ChangelogAuthor {
    
    @JsonProperty("self")
    private String self;
    
    @JsonProperty("accountId")
    private String accountId;
    
    @JsonProperty("displayName")
    private String displayName;
    
    @JsonProperty("active")
    private Boolean active;
    
    @JsonProperty("timeZone")
    private String timeZone;
    
    // Default constructor
    public ChangelogAuthor() {}
    
    // Constructor with required fields
    public ChangelogAuthor(String accountId, String displayName) {
        this.accountId = accountId;
        this.displayName = displayName;
    }
    
    // Getters and Setters
    public String getSelf() {
        return self;
    }
    
    public void setSelf(String self) {
        this.self = self;
    }
    
    public String getAccountId() {
        return accountId;
    }
    
    public void setAccountId(String accountId) {
        this.accountId = accountId;
    }
    
    public String getDisplayName() {
        return displayName;
    }
    
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
    
    public Boolean getActive() {
        return active;
    }
    
    public void setActive(Boolean active) {
        this.active = active;
    }
    
    public String getTimeZone() {
        return timeZone;
    }
    
    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }
    
    @Override
    public String toString() {
        return "ChangelogAuthor{" +
                "self='" + self + '\'' +
                ", accountId='" + accountId + '\'' +
                ", displayName='" + displayName + '\'' +
                ", active=" + active +
                ", timeZone='" + timeZone + '\'' +
                '}';
    }
}
