package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketProject {
    private String key;
    private Long id;
    private String name;
    private String description;
    private Boolean isPublic;
    private String type;
    private BitbucketLinks links;
}
