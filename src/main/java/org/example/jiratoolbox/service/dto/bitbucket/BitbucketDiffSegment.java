package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketDiffSegment {
    private String type;
    private List<BitbucketDiffLine> lines;
    private Boolean truncated;
}
