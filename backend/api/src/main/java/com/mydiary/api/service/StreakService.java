package com.mydiary.api.service;

import com.mydiary.api.dto.StreakResponse;
import com.mydiary.api.entity.User;
import com.mydiary.api.entity.UserStreak;
import com.mydiary.api.exception.ResourceNotFoundException;
import com.mydiary.api.repository.UserRepository;
import com.mydiary.api.repository.UserStreakRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class StreakService {

    private final UserStreakRepository userStreakRepository;
    private final UserRepository userRepository;

    public StreakService(UserStreakRepository userStreakRepository,
                         UserRepository userRepository){
        this.userRepository=userRepository;
        this.userStreakRepository= userStreakRepository;
    }

    @Transactional
    public void updateStreak(User user, LocalDate entryDate){

        UserStreak streak = userStreakRepository
                .findByUser(user)
                .orElseGet(()-> createNewStreak(user));

        LocalDate lastDate = streak.getLastEntryDate();

        if(lastDate == null){
            streak.setCurrentStreak(1);
        } else if (lastDate.equals(entryDate)) {
            return;
        } else if (lastDate.equals(entryDate.minusDays(1))) {
            streak.setCurrentStreak(streak.getCurrentStreak()+1);
        }else {
            streak.setCurrentStreak(1);
        }

        if(streak.getCurrentStreak() > streak.getLongestStreak()){
            streak.setLongestStreak(streak.getCurrentStreak());
        }

        streak.setLastEntryDate(entryDate);
        userStreakRepository.save(streak);
    }

    public StreakResponse getStreak(String email){
        User user = userRepository.findByEmail(email)
                .orElseThrow(()-> new ResourceNotFoundException("User not found"));

        UserStreak streak = userStreakRepository
                .findByUser(user)
                .orElseGet(()-> createNewStreak(user));

        boolean activeToday = streak.getLastEntryDate() != null
                && streak.getLastEntryDate().equals(LocalDate.now());

        return new StreakResponse(
                streak.getCurrentStreak(),
                streak.getLongestStreak(),
                streak.getLastEntryDate(),
                activeToday
        );
    }

    private UserStreak createNewStreak(User user) {
        UserStreak streak = new UserStreak();
        streak.setUser(user);
        streak.setCurrentStreak(0);
        streak.setLongestStreak(0);
        return userStreakRepository.save(streak);
    }
}
