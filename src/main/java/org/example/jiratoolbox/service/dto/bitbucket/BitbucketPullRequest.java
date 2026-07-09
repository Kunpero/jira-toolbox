package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

@Data
@Accessors(chain = true)
public class BitbucketPullRequest {
    private Long id;
    private Integer version;
    private String title;
    private String description;
    private String state;
    private Boolean open;
    private Boolean closed;
    private Long createdDate;
    private Long updatedDate;
    private Long closedDate;
    private BitbucketPullRequestRef fromRef;
    private BitbucketPullRequestRef toRef;
    private Boolean locked;
    private BitbucketParticipant author;
    private List<BitbucketParticipant> reviewers;
    private List<BitbucketParticipant> participants;
    private BitbucketLinks links;
    private Map<String, Object> properties;
}
