package org.example.jiratoolbox.service.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class IssueFields {
    private String summary;
    private String description;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
    private LocalDateTime created;
    
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
    private LocalDateTime updated;
    
    private IssueStatus status;
    private IssueType issuetype;
    private Project project;
    private User assignee;
    private User reporter;
    @JsonProperty("customfield_10022")
    private String storyPoints;
}
