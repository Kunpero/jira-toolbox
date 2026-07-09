package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketRepository {
    private Long id;
    private String slug;
    private String name;
    private String description;
    private String scmId;
    private String state;
    private String statusMessage;
    private Boolean forkable;
    private Boolean isPublic;
    private BitbucketProject project;
    private BitbucketLinks links;
}
