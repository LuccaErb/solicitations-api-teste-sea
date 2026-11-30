package com.sea.solicitations.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Grava a trilha (aspecto) e a lista para o ADMIN, com filtros opcionais por ação e alvo. */
public interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog auditLog);

    @Query("""
            select a from AuditLog a
            where (:action is null or a.action = :action)
              and (:targetId is null or a.targetId = :targetId)
            """)
    Page<AuditLog> search(String action, String targetId, Pageable pageable);
}
