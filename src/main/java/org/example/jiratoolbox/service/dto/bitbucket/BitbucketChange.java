package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketChange {
    private String contentId;
    private String fromContentId;
    private BitbucketPath path;
    private BitbucketPath srcPath;
    private Boolean executable;
    private Integer percentUnchanged;
    private String type;
    private String nodeType;
    private Boolean srcExecutable;
    private BitbucketLinks links;
}
