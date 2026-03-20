package com.mydiary.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class CreateEntryRequest {

    @NotBlank(message = "Body is required")
    private String body;

    @NotNull(message = "Entry date is required")
    private LocalDate entryDate;

    private String title;

    private String mood;

    private String moodEmoji;

    private Boolean isPublic = false;
}
