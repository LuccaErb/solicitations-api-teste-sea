package com.sea.solicitations.application.service;

import java.time.Clock;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.application.event.SolicitationChangedEvent;
import com.sea.solicitations.application.security.AuthenticatedUser;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.solicitation.Decision;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.infrastructure.audit.Audit;
import com.sea.solicitations.infrastructure.persistence.SolicitationRepository;

@Service
@Transactional
@RequiredArgsConstructor
public class AnalystSolicitationService {

    private final SolicitationRepository repository;
    private final SolicitationAccessPolicy accessPolicy;
    private final ApplicationEventPublisher events;
    private final Clock clock;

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
