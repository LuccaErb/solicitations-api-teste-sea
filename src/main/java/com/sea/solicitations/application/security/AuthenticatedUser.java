package com.sea.solicitations.application.security;

import java.util.Set;
import java.util.UUID;

import com.sea.solicitations.domain.user.Role;

public record AuthenticatedUser(UUID id, String email, Role role, Set<String> coverageUfs) {

    public AuthenticatedUser {
        coverageUfs = coverageUfs == null ? Set.of() : Set.copyOf(coverageUfs);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isAnalyst() {
        return role == Role.ANALYST;
    }

    public boolean covers(String uf) {
        return uf != null && coverageUfs.contains(uf);
    }
}
