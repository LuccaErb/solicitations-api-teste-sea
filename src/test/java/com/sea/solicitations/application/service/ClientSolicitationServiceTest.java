package com.sea.solicitations.application.service;

import static com.sea.solicitations.support.Fixtures.CLOCK;
import static com.sea.solicitations.support.Fixtures.NOW;
import static com.sea.solicitations.support.Fixtures.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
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
import com.sea.solicitations.domain.solicitation.Address;
import com.sea.solicitations.domain.solicitation.BasicData;
import com.sea.solicitations.domain.solicitation.Confirmation;
import com.sea.solicitations.domain.solicitation.Priority;
import com.sea.solicitations.domain.solicitation.ServiceType;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;
import com.sea.solicitations.infrastructure.cep.CepClient;
import com.sea.solicitations.infrastructure.cep.CepClient.CepAddress;
import com.sea.solicitations.infrastructure.persistence.SolicitationRepository;
import com.sea.solicitations.support.Fixtures;

@ExtendWith(MockitoExtension.class)
class ClientSolicitationServiceTest {

    static final CepAddress PAULISTA = new CepAddress("01310100", "Avenida Paulista", "Bela Vista", "São Paulo", "SP");

    @Mock
    SolicitationRepository repository;

    @Mock
    CepClient cep;

    @Mock
    ApplicationEventPublisher events;

    ClientSolicitationService service;
    AuthenticatedUser client;

    @BeforeEach
    void setUp() {
        service = new ClientSolicitationService(repository, cep, events, CLOCK);
        client = Fixtures.client();
    }

    void saveReturnsTheSolicitation() {
        when(repository.save(any(Solicitation.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    Solicitation stored(Solicitation solicitation) {
        when(repository.findById(solicitation.getId())).thenReturn(Optional.of(solicitation));
        return solicitation;
    }

    @Test
    void should_SaveDraftAndPublishEvent_When_CreatingSolicitation() {
        saveReturnsTheSolicitation();

        Solicitation created = service.create(client, Fixtures.BASIC_DATA);

        assertEquals(SolicitationStatus.DRAFT, created.getStatus());
        assertEquals(2, created.getCurrentStep());
        assertTrue(created.isOwnedBy(client.id()));
        verify(repository).save(created);
        verify(events).publishEvent(new SolicitationChangedEvent(created));
    }

    @Test
    void should_PrefillAddressFromCep_When_CepExists() {
        Solicitation draft = stored(Fixtures.draft(client.id()));
        when(cep.lookup("01310100")).thenReturn(PAULISTA);
        saveReturnsTheSolicitation();

        Solicitation updated = service.updateAddress(client, draft.getId(), "01310-100", "12A", "Sala 5");

        Address address = updated.getAddress();
        assertEquals("Avenida Paulista", address.street());
        assertEquals("SP", address.state());
        assertEquals("12A", address.number());
        assertEquals("Sala 5", address.complement());
        assertEquals(3, updated.getCurrentStep());
    }

    @Test
    void should_KeepDraftUnchanged_When_CepDoesNotExist() {
        Solicitation draft = stored(Fixtures.draft(client.id()));
        when(cep.lookup("99999999")).thenThrow(new BusinessException(ErrorCode.CEP_NOT_FOUND, "99999999"));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateAddress(client, draft.getId(), "99999-999", "10", null));

        assertEquals(ErrorCode.CEP_NOT_FOUND, ex.getError());
        assertEquals(Address.EMPTY, draft.getAddress());
        assertEquals(2, draft.getCurrentStep());
        verify(repository, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void should_ReturnServiceUnavailable_When_CepServiceIsDown() {
        Solicitation draft = stored(Fixtures.draft(client.id()));
        when(cep.lookup("01310100")).thenThrow(new BusinessException(ErrorCode.CEP_SERVICE_UNAVAILABLE));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.updateAddress(client, draft.getId(), "01310100", "10", null));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getError().status());
    }

    @Test
    void should_NotCallCepService_When_AddressStepIsLocked() {
        Solicitation draft = stored(Solicitation.newDraft(client.id(),
                new BasicData(ServiceType.MAINTENANCE, null, null), TODAY, NOW));

        assertThrows(BusinessException.class, () -> service.updateAddress(client, draft.getId(), "01310100", "10", null));

        verifyNoInteractions(cep);
    }

    @Test
    void should_ReturnNotFound_When_ClientAccessesAnotherClientsSolicitation() {
        Solicitation othersDraft = stored(Fixtures.draft(UUID.randomUUID()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.get(client, othersDraft.getId()));

        assertEquals(HttpStatus.NOT_FOUND, ex.getError().status());
        assertThrows(BusinessException.class, () -> service.submit(client, othersDraft.getId()));
        verify(repository, never()).save(any());
    }

    @Test
    void should_SubmitAndPublishOneEventPerChange_When_AllStepsAreFilled() {
        saveReturnsTheSolicitation();
        Solicitation draft = stored(service.create(client, new BasicData(ServiceType.INSPECTION, "Vistoria", null)));
        when(cep.lookup("01310100")).thenReturn(PAULISTA);

        service.updateBasicData(client, draft.getId(), Fixtures.BASIC_DATA);
        service.updateAddress(client, draft.getId(), "01310100", "100", null);
        Solicitation confirmed = service.updateConfirmation(client, draft.getId(),
                new Confirmation(Priority.HIGH, TODAY.plusDays(2), new BigDecimal("150"), true));
        assertTrue(confirmed.pendingIssues(TODAY).isEmpty());

        Solicitation submitted = service.submit(client, draft.getId());

        assertEquals(SolicitationStatus.SUBMITTED, submitted.getStatus());
        verify(events, times(5)).publishEvent(any(SolicitationChangedEvent.class));
    }

    @Test
    void should_RejectSubmitWithIssuesPerStep_When_StepsAreMissing() {
        Solicitation draft = stored(Fixtures.draft(client.id()));

        BusinessException ex = assertThrows(BusinessException.class, () -> service.submit(client, draft.getId()));

        assertEquals(List.of(2, 3), ex.getIssues().stream().map(i -> i.step()).distinct().sorted().toList());
        verify(repository, never()).save(any());
    }
}
