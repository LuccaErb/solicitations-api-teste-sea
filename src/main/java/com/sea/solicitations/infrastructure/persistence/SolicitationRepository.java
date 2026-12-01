package com.sea.solicitations.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.sea.solicitations.domain.solicitation.Solicitation;

public interface SolicitationRepository extends Repository<Solicitation, UUID> {

    Solicitation save(Solicitation solicitation);

    Optional<Solicitation> findById(UUID id);
}
