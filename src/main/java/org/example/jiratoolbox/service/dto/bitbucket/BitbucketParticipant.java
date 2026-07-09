package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketParticipant {
    private BitbucketUser user;
    private String role;
    private Boolean approved;
    private String status;
    private String lastReviewedCommit;
}
