package com.mydiary.api.repository;

import com.mydiary.api.entity.DiaryEntry;
import com.mydiary.api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DiaryEntryRepository extends JpaRepository<DiaryEntry, UUID> {

    List<DiaryEntry> findByUserOrderByEntryDateDesc(User user);

    Optional<DiaryEntry> findByIdAndUser(UUID id, User user);

    boolean existsByUserAndEntryDate(User user, LocalDate entryDate);

    List<DiaryEntry> findByIsPublicTrueOrderByEntryDateDesc();
}
