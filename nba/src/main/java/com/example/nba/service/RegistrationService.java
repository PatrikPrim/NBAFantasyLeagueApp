package com.example.nba.service;

import com.example.nba.model.AppUser;
import com.example.nba.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder; // Injected from SecurityConfig

    public RegistrationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public AppUser registerNewUser(String username, String rawPassword) {
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username already exists.");
        }

        AppUser user = new AppUser();

        // 1. Set details
        user.setUsername(username);
        //user.setEmail(email);

        // 2. HASH THE PASSWORD (The most important step!)
        user.setPassword(passwordEncoder.encode(rawPassword));

        // 3. Save to database
        return userRepository.save(user);
    }
}