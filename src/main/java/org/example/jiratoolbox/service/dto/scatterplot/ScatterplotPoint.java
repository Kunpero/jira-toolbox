package org.example.jiratoolbox.service.dto.scatterplot;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 * DTO representing a single point in a scatterplot for cycle time analysis
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScatterplotPoint {
    /**
     * The Jira issue key/name
     */
    private String issueName;
    
    /**
     * The cycle time in hours
     */
    private long cycleTime;

    private LocalDate departureDate;

    private Long storyPoints;
}
