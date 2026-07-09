package org.example.jiratoolbox.mcp;

import java.util.List;

public record ReportResult(
        String reportType,
        String startDate,
        String toDate,
        String extraJql,
        List<String> files) {
}
