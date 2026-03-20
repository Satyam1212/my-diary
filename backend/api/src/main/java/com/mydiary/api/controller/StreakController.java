package com.mydiary.api.controller;

import com.mydiary.api.dto.StreakResponse;
import com.mydiary.api.service.StreakService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/streaks")
public class StreakController {

    private final StreakService streakService;

    public StreakController(StreakService streakService){
        this.streakService = streakService;
    }

    @GetMapping
    public ResponseEntity<StreakResponse> getMyStreak(
            @AuthenticationPrincipal UserDetails userDetails
            ){
        StreakResponse response = streakService
                .getStreak(userDetails.getUsername());
        return ResponseEntity.ok(response);
    }
}
