package com.mydiary.api.repository;

import com.mydiary.api.entity.DiaryEntry;
import com.mydiary.api.entity.Reaction;
import com.mydiary.api.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ReactionRepository extends JpaRepository<Reaction, UUID> {

    Optional<Reaction> findByUserAndEntry(User user, DiaryEntry entry);

    List<Reaction> findByEntry(DiaryEntry entry);

    boolean existsByUserAndEntry(User user, DiaryEntry entry);

    void deleteByUserAndEntry(User user, DiaryEntry entry);
}
