package org.example.jiratoolbox.service.dto.report;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
public class BitbucketReportActivity {
    private LocalDateTime createdDate;
    private String action;
    private String commentAction;
    private BitbucketReportComment comment;
}
