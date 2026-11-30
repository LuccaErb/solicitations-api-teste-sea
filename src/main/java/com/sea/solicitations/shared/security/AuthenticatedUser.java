package com.sea.solicitations.shared.security;

import java.util.Set;
import java.util.UUID;

/**
 * Quem está executando o caso de uso. Java puro: é o único dado de identidade que os
 * módulos de negócio conhecem (não dependem do módulo identity nem do Spring Security).
 */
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
