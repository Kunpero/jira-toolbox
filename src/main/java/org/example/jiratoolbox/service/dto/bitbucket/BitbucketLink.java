package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketLink {
    private String href;
    private String name;
}
