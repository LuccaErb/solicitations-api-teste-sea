package com.sea.solicitations.solicitation.web;

import java.net.URI;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.shared.security.CurrentUser;
import com.sea.solicitations.solicitation.service.ClientSolicitationService;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.web.dto.request.AddressRequest;
import com.sea.solicitations.solicitation.web.dto.request.BasicDataRequest;
import com.sea.solicitations.solicitation.web.dto.request.ConfirmationRequest;
import com.sea.solicitations.solicitation.web.dto.response.SolicitationResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/solicitations")
@Tag(name = "Cliente - Solicitações")
public class ClientSolicitationController {

    private final ClientSolicitationService service;
    private final Clock clock;

    public ClientSolicitationController(ClientSolicitationService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @PostMapping
    @Operation(summary = "Cria um rascunho (DRAFT) já com a etapa 1 - dados básicos (pode ser parcial)")
    public ResponseEntity<SolicitationResponse> create(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user,
                                                       @Valid @RequestBody BasicDataRequest request) {
        SolicitationResponse created = toResponse(service.create(user, request.toDomain()));
        return ResponseEntity.created(URI.create("/solicitations/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalha uma solicitação minha, com currentStep e pendências")
    public SolicitationResponse get(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user, @PathVariable UUID id) {
        return toResponse(service.get(user, id));
    }

    @PutMapping("/{id}/basic-data")
    @Operation(summary = "Etapa 1 - salva dados básicos (rascunho)")
    public SolicitationResponse updateBasicData(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user,
                                                @PathVariable UUID id, @Valid @RequestBody BasicDataRequest request) {
        return toResponse(service.updateBasicData(user, id, request.toDomain()));
    }

    @PutMapping("/{id}/address")
    @Operation(summary = "Etapa 2 - CEP consultado no ViaCEP + número/complemento")
    public SolicitationResponse updateAddress(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user,
                                              @PathVariable UUID id, @Valid @RequestBody AddressRequest request) {
        return toResponse(service.updateAddress(user, id, request.cep(), request.number(), request.complement()));
    }

    @PutMapping("/{id}/confirmation")
    @Operation(summary = "Etapa 3 - prioridade, data preferencial, valor estimado e aceite dos termos")
    public SolicitationResponse updateConfirmation(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user,
                                                   @PathVariable UUID id, @Valid @RequestBody ConfirmationRequest request) {
        return toResponse(service.updateConfirmation(user, id, request.toDomain()));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submete (validação completa de todas as etapas). Só o dono, só em DRAFT")
    public SolicitationResponse submit(@Parameter(hidden = true) @CurrentUser AuthenticatedUser user, @PathVariable UUID id) {
        return toResponse(service.submit(user, id));
    }

    private SolicitationResponse toResponse(Solicitation solicitation) {
        return SolicitationResponse.from(solicitation, LocalDate.now(clock));
    }
}
