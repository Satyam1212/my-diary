package com.mydiary.api.service;

import com.mydiary.api.dto.CreateEntryRequest;
import com.mydiary.api.dto.EntryResponse;
import com.mydiary.api.dto.UpdateEntryRequest;
import com.mydiary.api.entity.DiaryEntry;
import com.mydiary.api.entity.User;
import com.mydiary.api.exception.ResourceNotFoundException;
import com.mydiary.api.repository.DiaryEntryRepository;
import com.mydiary.api.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class DiaryEntryService {

    private final DiaryEntryRepository diaryEntryRepository;
    private final UserRepository userRepository;
    private final StreakService streakService;

    public DiaryEntryService(DiaryEntryRepository diaryEntryRepository, UserRepository userRepository, StreakService streakService){
        this.diaryEntryRepository=diaryEntryRepository;
        this.userRepository= userRepository;
        this.streakService = streakService;
    }

    public EntryResponse createEntry(CreateEntryRequest request, String email){

        User user = userRepository.findByEmail(email).orElseThrow(()-> new ResourceNotFoundException(("User not found")));

        if(diaryEntryRepository.existsByUserAndEntryDate(user, request.getEntryDate())){
            throw new RuntimeException("You already have an entry for this date");

        }

        DiaryEntry entry = new DiaryEntry();

        entry.setUser(user);
        entry.setTitle(request.getTitle());
        entry.setBody(request.getBody());
        entry.setEntryDate(request.getEntryDate());
        entry.setMood(request.getMood());
        entry.setMoodEmoji(request.getMoodEmoji());
        entry.setIsPublic(request.getIsPublic() != null ? request.getIsPublic(): false);
        entry.setWordCount(countWords(request.getBody()));

        DiaryEntry saved = diaryEntryRepository.save(entry);

        streakService.updateStreak(user, request.getEntryDate());
        return mapToResponse(saved);
    }

    public List<EntryResponse> getMyEntries(String email){
        User user = userRepository.findByEmail(email)
                .orElseThrow(()-> new ResourceNotFoundException("User not found"));

        return diaryEntryRepository
                .findByUserOrderByEntryDateDesc(user)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

    }

    public EntryResponse getEntryById(UUID id, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        DiaryEntry entry = diaryEntryRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() -> new ResourceNotFoundException("Entry not found"));

        return mapToResponse(entry);
    }

    public EntryResponse updateEntry(UUID id, UpdateEntryRequest request, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        DiaryEntry entry = diaryEntryRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() -> new ResourceNotFoundException("Entry not found"));

        if (request.getTitle() != null) entry.setTitle(request.getTitle());
        if (request.getBody() != null) {
            entry.setBody(request.getBody());
            entry.setWordCount(countWords(request.getBody()));
        }
        if (request.getMood() != null) entry.setMood(request.getMood());
        if (request.getMoodEmoji() != null) entry.setMoodEmoji(request.getMoodEmoji());
        if (request.getIsPublic() != null) entry.setIsPublic(request.getIsPublic());

        DiaryEntry updated = diaryEntryRepository.save(entry);
        return mapToResponse(updated);
    }

    public void deleteEntry(UUID id, String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        DiaryEntry entry = diaryEntryRepository
                .findByIdAndUser(id, user)
                .orElseThrow(() -> new ResourceNotFoundException("Entry not found"));

        diaryEntryRepository.delete(entry);
    }

    public List<EntryResponse> getPublicEntries() {
        return diaryEntryRepository
                .findByIsPublicTrueOrderByEntryDateDesc()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private EntryResponse mapToResponse(DiaryEntry entry) {
        return new EntryResponse(
                entry.getId(),
                entry.getTitle(),
                entry.getBody(),
                entry.getEntryDate(),
                entry.getMood(),
                entry.getMoodEmoji(),
                entry.getIsPublic(),
                entry.getWordCount(),
                entry.getUser().getUsername(),
                entry.getUser().getAvatarEmoji(),
                entry.getCreatedAt(),
                entry.getUpdatedAt()
        );
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }
}
