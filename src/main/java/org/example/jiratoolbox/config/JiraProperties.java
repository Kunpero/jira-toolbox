package org.example.jiratoolbox.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "jira")
public class JiraProperties {
    private String baseUrl;
    private String username;
    private String password;
    private String apiToken;
}
