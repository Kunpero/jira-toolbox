package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketUser {
    private Long id;
    private String name;
    private String emailAddress;
    private String displayName;
    private Boolean active;
    private String slug;
    private String type;
    private BitbucketLinks links;
}
