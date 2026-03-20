package com.mydiary.api.service;

import com.mydiary.api.dto.AuthResponse;
import com.mydiary.api.dto.LoginRequest;
import com.mydiary.api.dto.RegisterRequest;
import com.mydiary.api.entity.User;
import com.mydiary.api.exception.EmailAlreadyExistsException;
import com.mydiary.api.exception.InvalidCredentialsException;
import com.mydiary.api.exception.UsernameAlreadyExistsException;
import com.mydiary.api.repository.UserRepository;
import com.mydiary.api.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService){
        this.userRepository=userRepository;
        this.passwordEncoder=passwordEncoder;
        this.jwtService=jwtService;
    }

    public AuthResponse register(RegisterRequest request){
        if(userRepository.existsByEmail(request.getEmail())){
            throw new EmailAlreadyExistsException("Email already registered");
        }

        if(userRepository.existsByUsername(request.getUsername())){
            throw new UsernameAlreadyExistsException("Username already taken");
        }

        User user = new User();
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setUsername(request.getUsername());
        user.setAvatarEmoji(request.getAvatarEmoji());
        user.setIsActive(true);

        User savedUser = userRepository.save(user);

        String token = jwtService.generateToken(savedUser.getEmail());

        return new AuthResponse(
                token,
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getAvatarEmoji()
        );
    }

    public AuthResponse login(LoginRequest request){
        User user= userRepository.findByEmail(request.getEmail())
                .orElseThrow(()-> new InvalidCredentialsException("Invalid credentials"));

        if(!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())){
            throw new InvalidCredentialsException("Invalid credentials");
        }

        if(!user.getIsActive()){
            throw new RuntimeException("Account is deactivated");
        }

        String token = jwtService.generateToken(user.getEmail());

        return new AuthResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getAvatarEmoji()
        );
    }
}
