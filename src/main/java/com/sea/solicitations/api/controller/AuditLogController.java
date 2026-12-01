package com.sea.solicitations.api.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.api.dto.response.AuditLogResponse;
import com.sea.solicitations.infrastructure.persistence.AuditLogRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/admin/audit-logs")
@Tag(name = "Admin")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogRepository auditLogs;

    @GetMapping
    @Operation(summary = "Trilha de auditoria, mais recentes primeiro - apenas ADMIN")
    public Page<AuditLogResponse> list(
            @Parameter(description = "Ex.: SOLICITATION_SUBMIT, SOLICITATION_DECIDE, ADMIN_CREATE_USER")
            @RequestParam(required = false) String action,
            @Parameter(description = "Id do alvo (solicitação ou usuário): o histórico dele")
            @RequestParam(required = false) String targetId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt", "id"));
        return auditLogs.search(action, targetId, pageable).map(AuditLogResponse::from);
    }
}
