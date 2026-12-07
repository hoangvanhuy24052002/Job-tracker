package com.jobtracker.user;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * TEMPORARY: stands in for the logged-in user until authentication exists (step 6 removes it).
 */
@Component
public class TemporaryUserProvider {

    private static final String TEST_EMAIL = "test@jobtracker.local";

    private final UserRepository userRepository;

    public TemporaryUserProvider(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public Long currentUserId() {
        return userRepository.findByEmail(TEST_EMAIL)
                .orElseGet(() -> userRepository.save(new User(TEST_EMAIL, "not-a-real-hash", "Test User")))
                .getId();
    }
}
