package com.sprintdesk.backend.auth;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sprintdesk.backend.auth.dto.RegisterRequest;
import com.sprintdesk.backend.auth.dto.UserResponse;
import com.sprintdesk.backend.common.EmailAlreadyExistsException;
import com.sprintdesk.backend.user.User;
import com.sprintdesk.backend.user.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        User user = new User(
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim()
        );

        return UserResponse.from(userRepository.save(user));
    }
}