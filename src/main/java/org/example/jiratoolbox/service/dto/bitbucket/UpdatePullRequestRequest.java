package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class UpdatePullRequestRequest {
    private Long id;
    private Integer version;
    private String title;
    private String description;
    private PullRequestRefRequest toRef;
    private List<ReviewerRequest> reviewers;

    @Data
    @Accessors(chain = true)
    public static class PullRequestRefRequest {
        private String id;
        private String displayId;
    }

    @Data
    @Accessors(chain = true)
    public static class ReviewerRequest {
        private UserRequest user;
        private Boolean approved;
        private String status;
    }

    @Data
    @Accessors(chain = true)
    public static class UserRequest {
        private String name;
    }
}
