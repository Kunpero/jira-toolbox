package org.example.jiratoolbox.cli;

import java.nio.file.Path;
import java.time.LocalDate;

public record CliArguments(
        ExecutionType type,
        LocalDate startDate,
        LocalDate toDate,
        String excludeLabels,
        Path usersFile
) {
}
