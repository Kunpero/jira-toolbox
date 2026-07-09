package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketMergeVeto {
    private String summaryMessage;
    private String detailedMessage;
}
