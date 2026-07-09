package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketPullRequestRef {
    private String id;
    private String displayId;
    private String latestCommit;
    private BitbucketRepository repository;
}
