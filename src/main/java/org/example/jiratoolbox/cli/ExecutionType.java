package org.example.jiratoolbox.cli;

public enum ExecutionType {
    REVIEW,
    KANBAN;

    public static ExecutionType fromCliValue(String value) {
        return switch (value.toLowerCase()) {
            case "review" -> REVIEW;
            case "kanban" -> KANBAN;
            default -> throw new CliParsingException("Unsupported --type: " + value);
        };
    }
}
