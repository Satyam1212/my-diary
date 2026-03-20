package com.mydiary.api.controller;

import com.mydiary.api.dto.CreateEntryRequest;
import com.mydiary.api.dto.EntryResponse;
import com.mydiary.api.dto.UpdateEntryRequest;
import com.mydiary.api.service.DiaryEntryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/entries")
public class DiaryEntryController {

    private final DiaryEntryService diaryEntryService;

    public DiaryEntryController(DiaryEntryService diaryEntryService){
        this.diaryEntryService=diaryEntryService;
    }

    @PostMapping
    public ResponseEntity<EntryResponse> createEntry(
            @Valid @RequestBody CreateEntryRequest request,
            @AuthenticationPrincipal UserDetails userDetails
            ){
        EntryResponse response = diaryEntryService
                .createEntry(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<List<EntryResponse>> getMyEntries(
            @AuthenticationPrincipal UserDetails userDetails
    ){
        List<EntryResponse> entries = diaryEntryService
                .getMyEntries(userDetails.getUsername());
        return ResponseEntity.ok(entries);
    }

    @PutMapping("/{id}")
    public ResponseEntity<EntryResponse> updateEntry(
            @PathVariable UUID id,
            @RequestBody UpdateEntryRequest request,
            @AuthenticationPrincipal UserDetails userDetails
            ){
        EntryResponse updated = diaryEntryService
                .updateEntry(id, request, userDetails.getUsername());
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEntry(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails
    ){
        diaryEntryService.deleteEntry(id, userDetails.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/public")
    public ResponseEntity<List<EntryResponse>> getPublicEntries(){
        List<EntryResponse> entries = diaryEntryService.getPublicEntries();
        return ResponseEntity.ok(entries);
    }

    @GetMapping("/{id}")
    public ResponseEntity<EntryResponse> getEntryById(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserDetails userDetails) {

        EntryResponse entry = diaryEntryService
                .getEntryById(id, userDetails.getUsername());
        return ResponseEntity.ok(entry);
    }
}

