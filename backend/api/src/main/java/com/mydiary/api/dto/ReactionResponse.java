package com.mydiary.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ReactionResponse {

    private UUID id;
    private String emoji;
    private String username;
    private String avatarEmoji;
    private LocalDateTime createdAt;
}
