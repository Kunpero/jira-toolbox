package org.example.jiratoolbox.service.dto;

import lombok.Data;
import lombok.experimental.Accessors;
import org.example.jiratoolbox.service.dto.report.BitbucketReportComment;

import java.util.ArrayList;
import java.util.List;

@Data
@Accessors(chain = true)
public class PullRequestData {
    private String title;
    private int reviewedCount = 0;
    private int approvedCount = 0;
    private int unapprovedCount = 0;
    private List<BitbucketReportComment> comments = new ArrayList<>();
}
