package com.mydiary.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StreakResponse {

    private Integer currentStreak;
    private Integer longestStreak;
    private LocalDate lastEntryDate;
    private boolean streakActiveToday;
}
