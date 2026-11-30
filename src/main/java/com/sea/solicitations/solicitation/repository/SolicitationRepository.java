package com.sea.solicitations.solicitation.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.repository.Repository;

import com.sea.solicitations.solicitation.model.Solicitation;

/**
 * Spring Data expondo só o que a aplicação usa (estende {@link Repository}, não JpaRepository):
 * a interface fica pequena e simples de mockar nos testes.
 */
public interface SolicitationRepository extends Repository<Solicitation, UUID> {

    Solicitation save(Solicitation solicitation);

    Optional<Solicitation> findById(UUID id);
}
