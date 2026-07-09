package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketDiff {
    private BitbucketPath source;
    private BitbucketPath destination;
    private List<BitbucketDiffHunk> hunks;
    private Boolean truncated;
}
