package org.example.jiratoolbox.service.dto.report;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;

@Data
@Accessors(chain = true)
public class BitbucketReportComment {
    private String author;
    private String text;
    private Long createdDate;
    private Long updatedDate;
    private List<BitbucketReportComment> comments;
}
