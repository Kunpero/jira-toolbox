package org.example.jiratoolbox.service.dto.report;

import lombok.Data;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
public class BitbucketReportUser {
    private String name;
}
