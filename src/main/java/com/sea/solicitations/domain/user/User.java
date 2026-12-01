package com.sea.solicitations.domain.user;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import lombok.Getter;
import lombok.NoArgsConstructor;

import com.sea.solicitations.domain.BrazilianStates;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.exception.FieldIssue;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor
public class User {

    @Id
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "email", nullable = false, length = 160)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    private Role role;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_coverage_ufs", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "uf", length = 2)
    private Set<String> coverageUfs = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static User create(String name, String email, String passwordHash, Role role, Set<String> coverageUfs,
                              Instant now) {
        User user = new User();
        user.id = UUID.randomUUID();
        user.name = Objects.requireNonNull(name, "name");
        user.email = normalizeEmail(Objects.requireNonNull(email, "email"));
        user.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        user.role = Objects.requireNonNull(role, "role");
        user.coverageUfs = validCoverage(role, coverageUfs == null ? Set.of() : coverageUfs);
        user.createdAt = now;
        user.updatedAt = now;
        return user;
    }

    public static String normalizeEmail(String email) {
        return email == null ? null : email.strip().toLowerCase(Locale.ROOT);
    }

    private static Set<String> validCoverage(Role role, Set<String> ufs) {
        if (ufs.isEmpty()) {
            if (role == Role.ANALYST) {
                throw new BusinessException(ErrorCode.ANALYST_COVERAGE_REQUIRED);
            }
            return new HashSet<>();
        }
        if (role != Role.ANALYST) {
            throw new BusinessException(ErrorCode.COVERAGE_ONLY_FOR_ANALYSTS);
        }
        List<FieldIssue> invalid = ufs.stream()
                .filter(uf -> BrazilianStates.normalize(uf) == null)
                .map(uf -> FieldIssue.of("coverageUfs", ErrorCode.INVALID_UF.message(uf)))
                .toList();
        if (!invalid.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_COVERAGE, invalid);
        }
        return ufs.stream().map(BrazilianStates::normalize).collect(Collectors.toCollection(HashSet::new));
    }

    public Set<String> getCoverageUfs() {
        return Set.copyOf(coverageUfs);
    }
}
