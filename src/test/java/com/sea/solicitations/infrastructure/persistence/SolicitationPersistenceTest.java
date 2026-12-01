package com.sea.solicitations.infrastructure.persistence;

import static com.sea.solicitations.support.Fixtures.ADDRESS_SP;
import static com.sea.solicitations.support.Fixtures.NOW;
import static com.sea.solicitations.support.Fixtures.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.sea.solicitations.domain.solicitation.Address;
import com.sea.solicitations.domain.solicitation.Review;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.domain.user.Role;
import com.sea.solicitations.domain.user.User;
import com.sea.solicitations.support.Fixtures;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Testcontainers(disabledWithoutDocker = true)
class SolicitationPersistenceTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    SolicitationRepository solicitations;

    @Autowired
    UserRepository users;

    UUID clientId;

    @BeforeEach
    void createClient() {
        String email = "cliente." + UUID.randomUUID() + "@test.com";
        clientId = users.save(User.create("Cliente", email, "hash", Role.CLIENT, Set.of(), NOW)).getId();
    }

    @Test
    void should_StoreAndLoadEmbeddedSteps_When_SavingSolicitation() {
        Solicitation submitted = solicitations.save(Fixtures.submitted(clientId, ADDRESS_SP));

        Solicitation loaded = solicitations.findById(submitted.getId()).orElseThrow();

        assertEquals(Fixtures.BASIC_DATA, loaded.getBasicData());
        assertEquals(ADDRESS_SP, loaded.getAddress());
        assertEquals(Fixtures.CONFIRMATION, loaded.getConfirmation());
        assertEquals(submitted.getStatus(), loaded.getStatus());
    }

    @Test
    void should_ReturnEmptyObjectsNotNull_When_StepsAreEmpty() {
        Solicitation draft = solicitations.save(Fixtures.draft(clientId));

        Solicitation loaded = solicitations.findById(draft.getId()).orElseThrow();

        assertEquals(Address.EMPTY, loaded.getAddress());
        assertEquals(Review.NONE, loaded.getReview());
        assertEquals(2, loaded.getCurrentStep());
    }

    @Test
    void should_RejectUpdate_When_SameVersionWasAlreadySaved() {
        UUID id = solicitations.save(Fixtures.draft(clientId)).getId();
        Solicitation first = solicitations.findById(id).orElseThrow();
        Solicitation second = solicitations.findById(id).orElseThrow();

        first.updateAddress(ADDRESS_SP, TODAY, NOW);
        solicitations.save(first);
        second.updateAddress(Fixtures.ADDRESS_RJ, TODAY, NOW);

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> solicitations.save(second));
    }
}
