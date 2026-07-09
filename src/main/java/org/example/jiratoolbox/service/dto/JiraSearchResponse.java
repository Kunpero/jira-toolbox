package org.example.jiratoolbox.service.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class JiraSearchResponse {
    private String expand;
    private Integer startAt;
    private Integer maxResults;
    private Integer total;
    private List<JiraIssue> issues;
}
