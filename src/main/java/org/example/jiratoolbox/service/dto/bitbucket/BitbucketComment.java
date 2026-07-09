package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketComment {
    private Long id;
    private Integer version;
    private String text;
    private BitbucketUser author;
    private Long createdDate;
    private Long updatedDate;
    private List<BitbucketComment> comments;
    private String severity;
    private String state;
    private BitbucketCommentAnchor anchor;
}
