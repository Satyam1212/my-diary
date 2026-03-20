package com.mydiary.api.service;

import com.mydiary.api.dto.ReactionRequest;
import com.mydiary.api.dto.ReactionResponse;
import com.mydiary.api.entity.DiaryEntry;
import com.mydiary.api.entity.Reaction;
import com.mydiary.api.entity.User;
import com.mydiary.api.exception.ResourceNotFoundException;
import com.mydiary.api.repository.DiaryEntryRepository;
import com.mydiary.api.repository.ReactionRepository;
import com.mydiary.api.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class ReactionService {

    private final ReactionRepository reactionRepository;
    private final UserRepository userRespository;
    private final DiaryEntryRepository diaryEntryRepository;

    public ReactionService(ReactionRepository reactionRepository,
                           UserRepository userRepository,
                           DiaryEntryRepository diaryEntryRepository){
        this.reactionRepository = reactionRepository;
        this.userRespository = userRepository;
        this.diaryEntryRepository = diaryEntryRepository;
    }

    @Transactional
    public ReactionResponse addOrUpdateReaction(UUID entryId,
                                                ReactionRequest request,
                                                String email){
        User user = userRespository.findByEmail(email)
                .orElseThrow(()-> new ResourceNotFoundException("User not found"));

        DiaryEntry entry = diaryEntryRepository.findById(entryId)
                .orElseThrow(()-> new ResourceNotFoundException("Entry not found"));

        if(!entry.getIsPublic()){
            throw new RuntimeException("Cannot react to a private entry");
        }

        Optional<Reaction> existing = reactionRepository
                .findByUserAndEntry(user, entry);

        Reaction reaction;

        if(existing.isPresent()){
            reaction = existing.get();
            reaction.setEmoji(request.getEmoji());
        }else{
            reaction = new Reaction();
            reaction.setUser(user);
            reaction.setEntry(entry);
            reaction.setEmoji(request.getEmoji());
        }

        Reaction saved = reactionRepository.save(reaction);
        return mapToResponse(saved);

    }

    @Transactional
    public void removeReaction(UUID entryId, String email){
        User user = userRespository.findByEmail(email)
                .orElseThrow(()-> new ResourceNotFoundException("User not found"));

        DiaryEntry entry = diaryEntryRepository.findById(entryId)
                .orElseThrow(()-> new ResourceNotFoundException("Entry not found"));

        if(!reactionRepository.existsByUserAndEntry(user, entry)){
            throw new ResourceNotFoundException("Reaction not found");
        }

        reactionRepository.deleteByUserAndEntry(user, entry);
    }

    public List<ReactionResponse> getReactionsForEntry(UUID entryId){
        DiaryEntry entry = diaryEntryRepository.findById(entryId)
                .orElseThrow(()-> new ResourceNotFoundException("Entry Not Found"));

        return reactionRepository.findByEntry(entry)
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    private ReactionResponse mapToResponse(Reaction reaction) {
        return new ReactionResponse(
                reaction.getId(),
                reaction.getEmoji(),
                reaction.getUser().getUsername(),
                reaction.getUser().getAvatarEmoji(),
                reaction.getCreatedAt()
        );
    }
}
