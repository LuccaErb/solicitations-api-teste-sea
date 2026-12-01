package com.sea.solicitations.api.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.sea.solicitations.domain.audit.AuditLog;

public record AuditLogResponse(Long id, Instant occurredAt, UUID actorId, String actorRole, String action,
                               String targetType, String targetId, String outcome, String errorCode,
                               long durationMs) {

    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(), log.getOccurredAt(), log.getActorId(), log.getActorRole(),
                log.getAction(), log.getTargetType(), log.getTargetId(), log.getOutcome(), log.getErrorCode(),
                log.getDurationMs());
    }
}
