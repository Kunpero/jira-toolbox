package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketCommit {
    private String id;
    private String displayId;
    private BitbucketUser author;
    private Long authorTimestamp;
    private BitbucketUser committer;
    private Long committerTimestamp;
    private String message;
    private List<BitbucketCommitParent> parents;
}
