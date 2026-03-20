package com.mydiary.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class EntryResponse {

    private UUID id;
    private String title;
    private String body;
    private LocalDate entryDate;
    private String mood;
    private String moodEmoji;
    private Boolean isPublic;
    private Integer wordCount;
    private String authorUsername;
    private String authorAvatarEmoji;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
