package org.example.jiratoolbox.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class JsonUtil {

    /**
     * Generates a dynamic json filename based on current date and time
     *
     * @return json filename in format: jira_statistics_YYYY-MM-DD_HH-mm-ss.json
     */
    public static String getJsonFilePath() {
        String name = "jira_data_%s_%s.json";
        LocalDate now = LocalDate.now();
        java.time.LocalTime currentTime = java.time.LocalTime.now();
        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter timeFormatter = DateTimeFormatter.ofPattern("HH-mm-ss");

        String dateStr = now.format(dateFormatter);
        String timeStr = currentTime.format(timeFormatter);

        return String.format(name, dateStr, timeStr);
    }
}
