package org.example.jiratoolbox.service.dto;

import lombok.Data;

@Data
public class IssueStatus {
    private String name;
    private StatusCategory statusCategory;
}
