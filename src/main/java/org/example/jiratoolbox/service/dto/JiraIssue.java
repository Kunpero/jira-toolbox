package org.example.jiratoolbox.service.dto;

import lombok.Data;
import org.example.jiratoolbox.service.dto.changelog.Changelog;

@Data
public class JiraIssue {
    private String expand;
    private String id;
    private String self;
    private String key;
    private IssueFields fields;
    private Changelog changelog;
}
