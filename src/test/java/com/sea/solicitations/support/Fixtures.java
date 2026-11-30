package com.sea.solicitations.support;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.shared.security.Role;
import com.sea.solicitations.solicitation.model.Address;
import com.sea.solicitations.solicitation.model.BasicData;
import com.sea.solicitations.solicitation.model.Confirmation;
import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.Solicitation;

/** Dados de teste compartilhados (relógio fixo e solicitações em cada fase do fluxo). */
public final class Fixtures {

    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-27T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    public static final Instant NOW = CLOCK.instant();
    public static final LocalDate TODAY = LocalDate.now(CLOCK);

    public static final BasicData BASIC_DATA =
            new BasicData(ServiceType.INSTALLATION, "Instalação de rede", "Instalar rede cabeada em 3 salas do escritório.");
    public static final Address ADDRESS_SP =
            new Address("01310100", "Avenida Paulista", "Bela Vista", "São Paulo", "SP", "12A", null);
    public static final Address ADDRESS_RJ =
            new Address("20040002", "Rua da Assembleia", "Centro", "Rio de Janeiro", "RJ", "100", null);
    public static final Confirmation CONFIRMATION =
            new Confirmation(Priority.MEDIUM, TODAY.plusDays(5), new BigDecimal("250.00"), true);

    private Fixtures() {
    }

    public static AuthenticatedUser client() {
        return new AuthenticatedUser(UUID.randomUUID(), "cliente@test.com", Role.CLIENT, Set.of());
    }

    public static AuthenticatedUser analyst(String... ufs) {
        return new AuthenticatedUser(UUID.randomUUID(), "analista@sea.local", Role.ANALYST, Set.of(ufs));
    }

    public static AuthenticatedUser admin() {
        return new AuthenticatedUser(UUID.randomUUID(), "admin@sea.local", Role.ADMIN, Set.of());
    }

    public static Solicitation draft(UUID clientId) {
        return Solicitation.newDraft(clientId, BASIC_DATA, TODAY, NOW);
    }

    public static Solicitation completeDraft(UUID clientId, Address address) {
        Solicitation s = draft(clientId);
        s.updateAddress(address, TODAY, NOW);
        s.updateConfirmation(CONFIRMATION, TODAY, NOW);
        return s;
    }

    public static Solicitation submitted(UUID clientId, Address address) {
        Solicitation s = completeDraft(clientId, address);
        s.submit(TODAY, NOW);
        return s;
    }
}
