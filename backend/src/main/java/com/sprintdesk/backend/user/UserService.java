package com.sprintdesk.backend.user;

import java.util.UUID;

import org.springframework.stereotype.Service;

import com.sprintdesk.backend.auth.dto.UserResponse;
import com.sprintdesk.backend.common.ResourceNotFoundException;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public UserResponse getById(UUID id) {
        return userRepository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}