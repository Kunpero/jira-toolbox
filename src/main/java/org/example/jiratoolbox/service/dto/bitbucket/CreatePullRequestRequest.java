package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class CreatePullRequestRequest {
    private String title;
    private String description;
    private String state;
    private Boolean open;
    private Boolean closed;
    private PullRequestRefRequest fromRef;
    private PullRequestRefRequest toRef;
    private Boolean locked;
    private List<ReviewerRequest> reviewers;

    @Data
    @Accessors(chain = true)
    public static class PullRequestRefRequest {
        private String id;
        private RepositoryRequest repository;
    }

    @Data
    @Accessors(chain = true)
    public static class RepositoryRequest {
        private String slug;
        private ProjectRequest project;
    }

    @Data
    @Accessors(chain = true)
    public static class ProjectRequest {
        private String key;
    }

    @Data
    @Accessors(chain = true)
    public static class ReviewerRequest {
        private UserRequest user;
    }

    @Data
    @Accessors(chain = true)
    public static class UserRequest {
        private String name;
    }
}
