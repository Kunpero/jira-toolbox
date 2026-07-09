package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class MergePullRequestRequest {
    private Integer version;
    private String message;
    private String strategyId;
}
