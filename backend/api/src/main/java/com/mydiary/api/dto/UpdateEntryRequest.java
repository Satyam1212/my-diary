package com.mydiary.api.dto;

import lombok.Data;

@Data
public class UpdateEntryRequest {

    private String title;
    private String body;
    private String mood;
    private String moodEmoji;
    private Boolean isPublic;
}
