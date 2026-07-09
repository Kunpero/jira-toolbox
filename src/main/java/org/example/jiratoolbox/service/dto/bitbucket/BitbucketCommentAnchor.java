package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketCommentAnchor {
    private String fromHash;
    private String toHash;
    private Integer line;
    private String lineType;
    private String fileType;
    private String path;
    private String srcPath;
    private Boolean orphaned;
    private String diffType;
}
