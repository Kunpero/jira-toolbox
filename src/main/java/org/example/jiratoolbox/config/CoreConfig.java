package org.example.jiratoolbox.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Base64;

@Configuration
public class CoreConfig {
    @Bean
    public RestTemplate restTemplate(JiraProperties jiraProperties) {
        String secret = resolveBasicAuthSecret(jiraProperties);
        return new RestTemplateBuilder()
                .defaultHeader(HttpHeaders.AUTHORIZATION, createBasicAuthHeader(secret))
                .build();
    }

    private static String resolveBasicAuthSecret(JiraProperties jiraProperties) {
        if (StringUtils.hasText(jiraProperties.getApiToken())) {
            if (!StringUtils.hasText(jiraProperties.getUsername())) {
                throw new IllegalStateException(
                        "jira.api-token is set but jira.username is blank; username is required for Basic authentication with an API token.");
            }
            return jiraProperties.getApiToken();
        }
        return jiraProperties.getPassword();
    }

    private String createBasicAuthHeader(String secret) {
        return "Bearer " + secret;
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

}
