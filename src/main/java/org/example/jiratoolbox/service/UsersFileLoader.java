package org.example.jiratoolbox.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class UsersFileLoader {

    private static final String BULLET_PREFIX = "- ";
    private static final String HTML_COMMENT_OPEN = "<!--";

    private final Path defaultPath;

    public UsersFileLoader(@Value("${jiraToolbox.usersFile:config/usersBNPL.md}") String defaultPath) {
        this.defaultPath = Path.of(defaultPath);
    }

    public List<String> load(Path explicitPath) {
        Path path = (explicitPath != null) ? explicitPath : defaultPath;

        if (!Files.exists(path)) {
            throw new IllegalArgumentException("Users file not found: " + path);
        }
        if (Files.isDirectory(path)) {
            throw new IllegalArgumentException("Users file path is a directory: " + path);
        }

        List<String> lines;
        try {
            lines = Files.readAllLines(path);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to read users file " + path + ": " + ex.getMessage(), ex);
        }

        List<String> users = new ArrayList<>();
        for (String raw : lines) {
            String trimmed = raw.trim();
            if (!trimmed.startsWith(BULLET_PREFIX)) {
                continue;
            }
            String afterDash = trimmed.substring(BULLET_PREFIX.length());
            int commentStart = afterDash.indexOf(HTML_COMMENT_OPEN);
            String name = (commentStart >= 0) ? afterDash.substring(0, commentStart) : afterDash;
            name = name.trim();
            if (!name.isEmpty()) {
                users.add(name);
            }
        }

        if (users.isEmpty()) {
            throw new IllegalArgumentException("Users file " + path
                    + " contains no usernames (expected lines starting with '- '). Add at least one entry.");
        }

        log.debug("Loaded {} users from {}", users.size(), path);
        return users;
    }
}
