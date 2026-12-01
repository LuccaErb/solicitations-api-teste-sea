package com.sea.solicitations.api.dto.response;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;

public record UserResponse(UUID id, String name, String email, Role role, Set<String> coverageUfs, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail(), user.getRole(),
                new TreeSet<>(user.getCoverageUfs()), user.getCreatedAt());
    }
}
