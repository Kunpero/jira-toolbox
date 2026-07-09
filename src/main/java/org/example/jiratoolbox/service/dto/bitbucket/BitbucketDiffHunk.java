package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketDiffHunk {
    private Integer sourceLine;
    private Integer sourceSpan;
    private Integer destinationLine;
    private Integer destinationSpan;
    private List<BitbucketDiffSegment> segments;
    private Boolean truncated;
}
