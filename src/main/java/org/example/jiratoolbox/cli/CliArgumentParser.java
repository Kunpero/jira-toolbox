package org.example.jiratoolbox.cli;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

public final class CliArgumentParser {

    private CliArgumentParser() {
    }

    public static CliArguments parse(String[] rawArgs, DateTimeFormatter formatter) {
        Map<String, String> values = new HashMap<>();

        for (int i = 0; i < rawArgs.length; i += 2) {
            String key = rawArgs[i];
            if (!isSupportedKey(key)) {
                throw new CliParsingException("Unknown argument: " + key);
            }
            if (i + 1 >= rawArgs.length) {
                throw new CliParsingException("Missing value for argument: " + key);
            }
            String canonical = normalizeKey(key);
            if (values.containsKey(canonical)) {
                throw new CliParsingException("Duplicate argument: " + canonical);
            }
            values.put(canonical, rawArgs[i + 1].trim());
        }

        String typeValue = required(values, "--type");
        String startDateValue = required(values, "--startDate");
        String toDateValue = required(values, "--toDate");

        ExecutionType type = ExecutionType.fromCliValue(typeValue);
        LocalDate startDate = parseDate("--startDate", startDateValue, formatter);
        LocalDate toDate = parseDate("--toDate", toDateValue, formatter);
        if (startDate.isAfter(toDate)) {
            throw new CliParsingException(
                    "--startDate must be on or before --toDate (got " + startDate + " .. " + toDate + ")");
        }

        if (type == ExecutionType.REVIEW && values.containsKey("--excludeLabels")) {
            throw new CliParsingException("--excludeLabels is only supported for kanban");
        }
        if (type == ExecutionType.KANBAN && values.containsKey("--usersFile")) {
            throw new CliParsingException("--usersFile is only supported for review");
        }

        String excludeLabels = values.get("--excludeLabels");
        if (excludeLabels != null && excludeLabels.isEmpty()) {
            excludeLabels = null;
        }

        String usersFileValue = values.get("--usersFile");
        Path usersFile = parseUsersFile(usersFileValue);

        return new CliArguments(type, startDate, toDate, excludeLabels, usersFile);
    }

    public static String usage() {
        return """
                Usage:
                  --type|-t <review|kanban> --startDate|-s <yyyy-MM-dd> --toDate|-e <yyyy-MM-dd> [--excludeLabels|-x <jql-fragment>] [--usersFile|-u <path>]

                Date range: --startDate|-s must be on or before --toDate|-e (inclusive on both ends).
                --excludeLabels is only supported for kanban; --usersFile is only supported for review.
                --usersFile points at a markdown file with one '- <username>' bullet per line; defaults to config/usersBNPL.md when omitted.

                Examples:
                  --type review --startDate 2025-10-01 --toDate 2026-03-03
                  --type review --startDate 2025-10-01 --toDate 2026-03-03 --usersFile config/usersBNPL.md
                  --type kanban --startDate 2025-10-01 --toDate 2026-03-03 --excludeLabels '(labels not in (new_developer,outlier) or labels is empty)'
                """;
    }

    private static boolean isSupportedKey(String key) {
        return key.equals("--type") || key.equals("-t")
                || key.equals("--startDate") || key.equals("-s")
                || key.equals("--toDate") || key.equals("-e")
                || key.equals("--excludeLabels") || key.equals("-x")
                || key.equals("--usersFile") || key.equals("-u");
    }

    private static String normalizeKey(String key) {
        return switch (key) {
            case "-t" -> "--type";
            case "-s" -> "--startDate";
            case "-e" -> "--toDate";
            case "-x" -> "--excludeLabels";
            case "-u" -> "--usersFile";
            default -> key;
        };
    }

    private static String required(Map<String, String> values, String key) {
        if (!values.containsKey(key)) {
            throw new CliParsingException("Missing required argument: " + key);
        }
        return values.get(key);
    }

    private static LocalDate parseDate(String key, String value, DateTimeFormatter formatter) {
        try {
            return LocalDate.parse(value, formatter);
        } catch (DateTimeParseException ex) {
            throw new CliParsingException("Invalid date for " + key + ": " + value);
        }
    }

    private static Path parseUsersFile(String value) {
        // value has already been trimmed at line 31, so empty here means whitespace-only or absent.
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return Path.of(value);
        } catch (InvalidPathException ex) {
            throw new CliParsingException("Invalid path for --usersFile: " + value);
        }
    }
}
