package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketActivity {
    private Long id;
    private Long createdDate;
    private BitbucketUser user;
    private String action;
    private String commentAction;
    private BitbucketComment comment;
    private BitbucketCommit commit;
}
