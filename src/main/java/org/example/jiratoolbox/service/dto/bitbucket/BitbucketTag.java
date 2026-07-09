package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketTag {
    private String id;
    private String displayId;
    private String type;
    private String latestCommit;
    private String latestChangeset;
    private String hash;
}
