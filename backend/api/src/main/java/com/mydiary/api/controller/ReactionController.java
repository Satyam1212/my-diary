package com.mydiary.api.controller;

import com.mydiary.api.dto.ReactionRequest;
import com.mydiary.api.dto.ReactionResponse;
import com.mydiary.api.service.ReactionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/entries/{entryId}/reactions")
public class ReactionController {

    private final ReactionService reactionService;

    public ReactionController(ReactionService reactionService) {
        this.reactionService = reactionService;
    }

    @PostMapping
    public ResponseEntity<ReactionResponse> addOrUpdateReaction(
            @PathVariable UUID entryId,
            @Valid @RequestBody ReactionRequest request,
            @AuthenticationPrincipal UserDetails userDetails) {

        ReactionResponse response = reactionService
                .addOrUpdateReaction(entryId, request, userDetails.getUsername());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping
    public ResponseEntity<Void> removeReaction(
            @PathVariable UUID entryId,
            @AuthenticationPrincipal UserDetails userDetails) {

        reactionService.removeReaction(entryId, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<List<ReactionResponse>> getReactions(
            @PathVariable UUID entryId) {

        List<ReactionResponse> reactions =
                reactionService.getReactionsForEntry(entryId);
        return ResponseEntity.ok(reactions);
    }
}