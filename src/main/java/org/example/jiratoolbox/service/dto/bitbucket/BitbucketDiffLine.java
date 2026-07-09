package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketDiffLine {
    private Integer source;
    private Integer destination;
    private String line;
    private Boolean truncated;
    private String conflictMarker;
}
