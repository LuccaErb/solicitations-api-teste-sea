package com.sea.solicitations.solicitation.service;

import static com.sea.solicitations.support.Fixtures.ADDRESS_RJ;
import static com.sea.solicitations.support.Fixtures.ADDRESS_SP;
import static com.sea.solicitations.support.Fixtures.CLOCK;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.error.ErrorCode;
import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.solicitation.model.Decision;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.model.SolicitationStatus;
import com.sea.solicitations.solicitation.repository.SolicitationRepository;
import com.sea.solicitations.support.Fixtures;

@ExtendWith(MockitoExtension.class)
class AnalystSolicitationServiceTest {

    @Mock
    SolicitationRepository repository;

    @Mock
    ApplicationEventPublisher events;

    AnalystSolicitationService service;
    AuthenticatedUser analystSp;
    Solicitation spSolicitation;
    Solicitation rjSolicitation;

    @BeforeEach
    void setUp() {
        service = new AnalystSolicitationService(repository, new SolicitationAccessPolicy(), events, CLOCK);
        analystSp = Fixtures.analyst("SP");
        spSolicitation = Fixtures.submitted(UUID.randomUUID(), ADDRESS_SP);
        rjSolicitation = Fixtures.submitted(UUID.randomUUID(), ADDRESS_RJ);
    }

    /** O repositório devolve o que recebeu, como o save do Spring Data. */
    void saveReturnsTheSolicitation() {
        when(repository.save(any(Solicitation.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    /** A solicitação já está no banco. */
    Solicitation stored(Solicitation solicitation) {
        when(repository.findById(solicitation.getId())).thenReturn(Optional.of(solicitation));
        return solicitation;
    }

    @Test
    void analystReviewsSolicitationInsideCoverage() {
        stored(spSolicitation);
        saveReturnsTheSolicitation();

        service.startReview(analystSp, spSolicitation.getId());
        Solicitation decided = service.decide(analystSp, spSolicitation.getId(), Decision.APPROVE, "Documentação ok.");

        assertEquals(SolicitationStatus.APPROVED, decided.getStatus());
        assertEquals(analystSp.id(), decided.getReview().reviewerId());
        verify(events, times(2)).publishEvent(any(SolicitationChangedEvent.class));
    }

    @Test
    void analystCannotAccessUfOutsideCoverage() {
        stored(rjSolicitation);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.get(analystSp, rjSolicitation.getId()));

        assertEquals(HttpStatus.FORBIDDEN, ex.getError().status());
        assertEquals(ErrorCode.UF_OUT_OF_COVERAGE, ex.getError());
        assertThrows(BusinessException.class, () -> service.startReview(analystSp, rjSolicitation.getId()));
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void draftsAreInvisibleToAnalysts() {
        Solicitation draft = stored(Fixtures.completeDraft(UUID.randomUUID(), ADDRESS_SP));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(analystSp, draft.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getError().status());
    }

    @Test
    void adminSeesEveryUfAndCanOverrideAnotherAnalystsReview() {
        stored(rjSolicitation);
        saveReturnsTheSolicitation();
        service.startReview(Fixtures.analyst("RJ"), rjSolicitation.getId());
        AuthenticatedUser admin = Fixtures.admin();

        assertDoesNotThrow(() -> service.get(admin, rjSolicitation.getId()));
        Solicitation decided = service.decide(admin, rjSolicitation.getId(), Decision.REJECT, "Decisão administrativa.");

        assertEquals(SolicitationStatus.REJECTED, decided.getStatus());
    }

    @Test
    void clientsCannotUseAnalystUseCases() {
        stored(spSolicitation);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.get(Fixtures.client(), spSolicitation.getId()));

        assertEquals(ErrorCode.REVIEW_NOT_ALLOWED, ex.getError());
    }

    @Test
    void unknownSolicitationIsNotFound() {
        UUID unknownId = UUID.randomUUID();
        when(repository.findById(unknownId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(analystSp, unknownId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getError().status());
    }
}
