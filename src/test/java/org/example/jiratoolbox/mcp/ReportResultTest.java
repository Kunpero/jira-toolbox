package org.example.jiratoolbox.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReportResultTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void serializesAllFieldsIncludingNullExtraJqlForCodeReview() throws Exception {
        ReportResult result = new ReportResult(
                "code_review",
                "2025-10-01",
                "2026-03-03",
                null,
                List.of("/abs/archive/2026-04-30/code_review_2026-04-30.csv"));

        String json = mapper.writeValueAsString(result);

        assertThat(json).contains("\"reportType\":\"code_review\"");
        assertThat(json).contains("\"startDate\":\"2025-10-01\"");
        assertThat(json).contains("\"toDate\":\"2026-03-03\"");
        assertThat(json).contains("\"extraJql\":null");
        assertThat(json).contains("\"files\":[\"/abs/archive/2026-04-30/code_review_2026-04-30.csv\"]");
    }

    @Test
    void serializesExtraJqlForKanban() throws Exception {
        ReportResult result = new ReportResult(
                "kanban",
                "2025-10-01",
                "2026-03-03",
                "(labels not in (outlier))",
                List.of("/abs/archive/jira_data_2026-04-30.json"));

        String json = mapper.writeValueAsString(result);

        assertThat(json).contains("\"extraJql\":\"(labels not in (outlier))\"");
    }
}
