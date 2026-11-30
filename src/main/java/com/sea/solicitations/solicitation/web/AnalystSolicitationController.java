package com.sea.solicitations.solicitation.web;

import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.shared.security.CurrentUser;
import com.sea.solicitations.solicitation.service.AnalystSolicitationService;
import com.sea.solicitations.solicitation.search.SearchFilter;
import com.sea.solicitations.solicitation.search.SolicitationSearchService;
import com.sea.solicitations.solicitation.search.SolicitationSummary;
import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.SolicitationStatus;
import com.sea.solicitations.solicitation.web.dto.request.DecisionRequest;
import com.sea.solicitations.solicitation.web.dto.response.SolicitationResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@RestController
@RequestMapping("/analyst/solicitations")
@Tag(name = "Analista - Solicitações")
public class AnalystSolicitationController {

    private final AnalystSolicitationService service;
    private final SolicitationSearchService searchService;
    private final Clock clock;

    public AnalystSolicitationController(AnalystSolicitationService service, SolicitationSearchService searchService,
                                         Clock clock) {
        this.service = service;
        this.searchService = searchService;
        this.clock = clock;
    }

    @GetMapping("/search")
    @Operation(summary = "Busca no Elasticsearch. Para ANALYST o filtro de UF é forçado ao seu coverage")
    public Page<SolicitationSummary> search(
            @Parameter(hidden = true) @CurrentUser AuthenticatedUser user,
            @Parameter(description = "Texto livre (título, descrição, cidade, bairro), tolerante a erros de digitação")
            @RequestParam(required = false) String q,
            @RequestParam(required = false) SolicitationStatus status,
            @RequestParam(required = false) ServiceType serviceType,
            @RequestParam(required = false) Priority priority,
            @Parameter(description = "UF. Para ANALYST, só vale se estiver no coverage; fora dele é ignorada")
            @RequestParam(required = false) String state,
            @Parameter(description = "Data de criação inicial (yyyy-MM-dd), inclusive")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
            @Parameter(description = "Data de criação final (yyyy-MM-dd), inclusive")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @Parameter(description = "campo,direcao - campos: createdAt, submittedAt, updatedAt, priority, "
                    + "estimatedValue, preferredDate, title. Padrão: relevância (com q) ou createdAt,desc")
            @RequestParam(required = false) String sort) {
        SearchFilter filter = new SearchFilter(q, status, serviceType, priority, state, dateFrom, dateTo);
        return searchService.search(user, filter, PageRequest.of(page, size), sort);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha uma solicitação (só se a UF estiver no coverage do analista)")
    public SolicitationResponse get(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user, @PathVariable UUID id) {
        return SolicitationResponse.from(service.get(user, id), LocalDate.now(clock));
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "SUBMITTED → IN_REVIEW (opcional, recomendado)")
    public SolicitationResponse start(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user, @PathVariable UUID id) {
        return SolicitationResponse.from(service.startReview(user, id), LocalDate.now(clock));
    }

    @PostMapping("/{id}/decide")
    @Operation(summary = "APPROVE ou REJECT com comentário (10 a 1000 caracteres)")
    public SolicitationResponse decide(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user, @PathVariable UUID id,
                                       @Valid @RequestBody DecisionRequest request) {
        return SolicitationResponse.from(service.decide(user, id, request.decision(), request.comment()),
                LocalDate.now(clock));
    }
}
