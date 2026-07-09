package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketLinks {
    private List<BitbucketLink> self;
    private List<BitbucketLink> clone;
}
