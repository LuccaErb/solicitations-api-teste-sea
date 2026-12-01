package com.sea.solicitations.application.service;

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

import com.sea.solicitations.application.event.SolicitationChangedEvent;
import com.sea.solicitations.application.security.AuthenticatedUser;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.solicitation.Decision;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;
import com.sea.solicitations.infrastructure.persistence.SolicitationRepository;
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

    void saveReturnsTheSolicitation() {
        when(repository.save(any(Solicitation.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    Solicitation stored(Solicitation solicitation) {
        when(repository.findById(solicitation.getId())).thenReturn(Optional.of(solicitation));
        return solicitation;
    }

    @Test
    void should_StartAndDecideReview_When_UfIsInsideCoverage() {
        stored(spSolicitation);
        saveReturnsTheSolicitation();

        service.startReview(analystSp, spSolicitation.getId());
        Solicitation decided = service.decide(analystSp, spSolicitation.getId(), Decision.APPROVE, "Documentação ok.");

        assertEquals(SolicitationStatus.APPROVED, decided.getStatus());
        assertEquals(analystSp.id(), decided.getReview().reviewerId());
        verify(events, times(2)).publishEvent(any(SolicitationChangedEvent.class));
    }

    @Test
    void should_DenyAccess_When_UfIsOutsideCoverage() {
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
    void should_ReturnNotFound_When_AnalystOpensDraft() {
        Solicitation draft = stored(Fixtures.completeDraft(UUID.randomUUID(), ADDRESS_SP));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(analystSp, draft.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getError().status());
    }

    @Test
    void should_OverrideAnotherAnalystsReview_When_UserIsAdmin() {
        stored(rjSolicitation);
        saveReturnsTheSolicitation();
        service.startReview(Fixtures.analyst("RJ"), rjSolicitation.getId());
        AuthenticatedUser admin = Fixtures.admin();

        assertDoesNotThrow(() -> service.get(admin, rjSolicitation.getId()));
        Solicitation decided = service.decide(admin, rjSolicitation.getId(), Decision.REJECT, "Decisão administrativa.");

        assertEquals(SolicitationStatus.REJECTED, decided.getStatus());
    }

    @Test
    void should_DenyReview_When_UserIsClient() {
        stored(spSolicitation);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.get(Fixtures.client(), spSolicitation.getId()));

        assertEquals(ErrorCode.REVIEW_NOT_ALLOWED, ex.getError());
    }

    @Test
    void should_ReturnNotFound_When_SolicitationDoesNotExist() {
        UUID unknownId = UUID.randomUUID();
        when(repository.findById(unknownId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(analystSp, unknownId));

        assertEquals(HttpStatus.NOT_FOUND, ex.getError().status());
    }
}
