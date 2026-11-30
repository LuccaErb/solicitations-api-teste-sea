package com.sea.solicitations.solicitation.service;

import com.sea.solicitations.shared.error.ErrorCode;
import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sea.solicitations.audit.Audit;
import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.solicitation.model.Decision;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.repository.SolicitationRepository;

/** Casos de uso do ANALYST (e do ADMIN, que não tem restrição de UF). */
@Service
@Transactional
public class AnalystSolicitationService {

    private final SolicitationRepository repository;
    private final SolicitationAccessPolicy accessPolicy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public AnalystSolicitationService(SolicitationRepository repository, SolicitationAccessPolicy accessPolicy,
                                      ApplicationEventPublisher events, Clock clock) {
        this.repository = repository;
        this.accessPolicy = accessPolicy;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Solicitation get(AuthenticatedUser user, UUID id) {
        return loadReviewable(user, id);
    }

    @Audit(action = "SOLICITATION_START_REVIEW", targetType = "SOLICITATION", targetId = "#id")
    public Solicitation startReview(AuthenticatedUser user, UUID id) {
        Solicitation solicitation = loadReviewable(user, id);
        solicitation.startReview(user.id(), clock.instant());
        return persist(solicitation);
    }

    @Audit(action = "SOLICITATION_DECIDE", targetType = "SOLICITATION", targetId = "#id")
    public Solicitation decide(AuthenticatedUser user, UUID id, Decision decision, String comment) {
        Solicitation solicitation = loadReviewable(user, id);
        solicitation.decide(decision, comment, user.id(), user.isAdmin(), clock.instant());
        return persist(solicitation);
    }

    private Solicitation loadReviewable(AuthenticatedUser user, UUID id) {
        Solicitation solicitation = repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.SOLICITATION_NOT_FOUND));
        accessPolicy.assertCanReview(user, solicitation);
        return solicitation;
    }

    private Solicitation persist(Solicitation solicitation) {
        Solicitation saved = repository.save(solicitation);
        events.publishEvent(new SolicitationChangedEvent(saved));
        return saved;
    }
}
