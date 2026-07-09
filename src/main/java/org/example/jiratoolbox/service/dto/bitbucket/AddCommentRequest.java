package org.example.jiratoolbox.service.dto.bitbucket;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class AddCommentRequest {
    private String text;
    private ParentRequest parent;
    private AnchorRequest anchor;

    @Data
    @Accessors(chain = true)
    public static class ParentRequest {
        private Long id;
    }

    @Data
    @Accessors(chain = true)
    public static class AnchorRequest {
        private Integer line;
        private String lineType;
        private String fileType;
        private String path;
        private String srcPath;
    }
}
