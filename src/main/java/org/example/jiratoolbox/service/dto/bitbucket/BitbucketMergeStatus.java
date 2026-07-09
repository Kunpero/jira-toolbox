package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketMergeStatus {
    private Boolean canMerge;
    private Boolean conflicted;
    private String outcome;
    private List<BitbucketMergeVeto> vetoes;
}
