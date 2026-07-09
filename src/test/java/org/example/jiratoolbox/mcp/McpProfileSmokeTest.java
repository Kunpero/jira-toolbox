package org.example.jiratoolbox.mcp;

import org.example.jiratoolbox.cli.CliRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "jira.username=test",
        "jira.password=test",
        "bitbucket.base-url=http://localhost",
        "bitbucket.token=test",
        "spring.ai.mcp.server.stdio=false"
})
@ActiveProfiles("mcp")
class McpProfileSmokeTest {

    @MockitoBean
    RestTemplate restTemplate;

    @Autowired
    ApplicationContext ctx;

    @Test
    void mcpProfileRegistersMcpToolsAndOmitsCliRunner() {
        assertThat(ctx.getBeansOfType(JiraToolboxMcpTools.class)).hasSize(1);
        assertThat(ctx.getBeansOfType(CliRunner.class)).isEmpty();
    }
}
