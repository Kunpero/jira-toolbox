package org.example.jiratoolbox.cli;

import io.modelcontextprotocol.server.McpSyncServer;
import org.example.jiratoolbox.mcp.JiraToolboxMcpTools;
import org.example.jiratoolbox.service.CodeReviewService;
import org.example.jiratoolbox.service.KanbanDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        args = {"--type", "review", "--startDate", "2025-01-01", "--toDate", "2025-01-02"},
        properties = {
                "jira.username=test",
                "jira.password=test",
                "bitbucket.base-url=http://localhost",
                "bitbucket.token=test"
        }
)
@ActiveProfiles("cli")
class CliProfileSmokeTest {

    @MockitoBean
    RestTemplate restTemplate;

    @MockitoBean
    CodeReviewService codeReviewService;

    @MockitoBean
    KanbanDataService kanbanDataService;

    @Autowired
    ApplicationContext ctx;

    @Test
    void cliProfileRegistersCliRunnerOnly() {
        assertThat(ctx.getBeansOfType(CliRunner.class)).hasSize(1);
        assertThat(ctx.getBeansOfType(JiraToolboxMcpTools.class)).isEmpty();
        assertThat(ctx.getBeansOfType(McpSyncServer.class)).isEmpty();
    }
}
