package com.sea.solicitations.solicitation.service;

import com.sea.solicitations.shared.error.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sea.solicitations.audit.Audit;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.solicitation.cep.CepClient;
import com.sea.solicitations.solicitation.cep.CepClient.CepAddress;
import com.sea.solicitations.solicitation.model.Address;
import com.sea.solicitations.solicitation.model.BasicData;
import com.sea.solicitations.solicitation.model.Confirmation;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.model.SolicitationRules;
import com.sea.solicitations.solicitation.repository.SolicitationRepository;

/**
 * Casos de uso do CLIENT. Toda operação começa por {@link #loadOwned}: o cliente só enxerga e
 * altera as próprias solicitações (as de outros respondem NOT_FOUND, sem revelar existência).
 */
@Service
@Transactional
public class ClientSolicitationService {

    private final SolicitationRepository repository;
    private final CepClient cepClient;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ClientSolicitationService(SolicitationRepository repository, CepClient cepClient,
                                     ApplicationEventPublisher events, Clock clock) {
        this.repository = repository;
        this.cepClient = cepClient;
        this.events = events;
        this.clock = clock;
    }

    @Audit(action = "SOLICITATION_CREATE", targetType = "SOLICITATION", targetId = "#result?.id")
    public Solicitation create(AuthenticatedUser user, BasicData basicData) {
        return persist(Solicitation.newDraft(user.id(), basicData, today(), clock.instant()));
    }

    public Solicitation updateBasicData(AuthenticatedUser user, UUID id, BasicData basicData) {
        Solicitation solicitation = loadOwned(user, id);
        solicitation.updateBasicData(basicData, today(), clock.instant());
        return persist(solicitation);
    }

    /**
     * Rua, bairro, cidade e UF vêm do serviço de CEP. CEP inexistente ou serviço fora abortam a
     * operação: nada é alterado e a etapa 2 não conclui.
     */
    public Solicitation updateAddress(AuthenticatedUser user, UUID id, String cep, String number, String complement) {
        Solicitation solicitation = loadOwned(user, id);
        solicitation.assertCanEditStep(SolicitationRules.STEP_ADDRESS); // não chama o serviço externo à toa
        CepAddress found = cepClient.lookup(cep.replace("-", ""));
        solicitation.updateAddress(new Address(found.cep(), found.street(), found.neighborhood(), found.city(),
                found.state(), number, complement), today(), clock.instant());
        return persist(solicitation);
    }

    public Solicitation updateConfirmation(AuthenticatedUser user, UUID id, Confirmation confirmation) {
        Solicitation solicitation = loadOwned(user, id);
        solicitation.updateConfirmation(confirmation, today(), clock.instant());
        return persist(solicitation);
    }

    @Audit(action = "SOLICITATION_SUBMIT", targetType = "SOLICITATION", targetId = "#id")
    public Solicitation submit(AuthenticatedUser user, UUID id) {
        Solicitation solicitation = loadOwned(user, id);
        solicitation.submit(today(), clock.instant());
        return persist(solicitation);
    }

    @Transactional(readOnly = true)
    public Solicitation get(AuthenticatedUser user, UUID id) {
        return loadOwned(user, id);
    }

    private Solicitation loadOwned(AuthenticatedUser user, UUID id) {
        return repository.findById(id)
                .filter(s -> s.isOwnedBy(user.id()))
                .orElseThrow(() -> new BusinessException(ErrorCode.SOLICITATION_NOT_FOUND));
    }

    private Solicitation persist(Solicitation solicitation) {
        Solicitation saved = repository.save(solicitation);
        events.publishEvent(new SolicitationChangedEvent(saved));
        return saved;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
