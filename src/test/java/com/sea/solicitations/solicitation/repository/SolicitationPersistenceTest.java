package com.sea.solicitations.solicitation.repository;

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

import com.sea.solicitations.identity.model.User;
import com.sea.solicitations.identity.repository.UserRepository;
import com.sea.solicitations.shared.security.Role;
import com.sea.solicitations.solicitation.model.Address;
import com.sea.solicitations.solicitation.model.Review;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.support.Fixtures;

/**
 * Mapeamento JPA contra um PostgreSQL de verdade (Testcontainers), com o schema do Flyway:
 * os {@code @Embeddable} gravam e voltam iguais, etapa vazia volta como EMPTY/NONE e o
 * {@code @Version} barra uma gravação concorrente.
 *
 * <p>Sem transação de teste ({@code NOT_SUPPORTED}): cada chamada ao repositório abre e fecha a
 * sua, como em produção, e as entidades lidas ficam desanexadas.
 */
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
    void embeddedStepsAreStoredAndLoadedBack() {
        Solicitation submitted = solicitations.save(Fixtures.submitted(clientId, ADDRESS_SP));

        Solicitation loaded = solicitations.findById(submitted.getId()).orElseThrow();

        assertEquals(Fixtures.BASIC_DATA, loaded.getBasicData());
        assertEquals(ADDRESS_SP, loaded.getAddress());
        assertEquals(Fixtures.CONFIRMATION, loaded.getConfirmation());
        assertEquals(submitted.getStatus(), loaded.getStatus());
    }

    @Test
    void emptyStepsComeBackAsEmptyObjectsNotNull() {
        Solicitation draft = solicitations.save(Fixtures.draft(clientId));

        Solicitation loaded = solicitations.findById(draft.getId()).orElseThrow();

        assertEquals(Address.EMPTY, loaded.getAddress());
        assertEquals(Review.NONE, loaded.getReview());
        assertEquals(2, loaded.getCurrentStep());
    }

    @Test
    void concurrentUpdateOfTheSameVersionIsRejected() {
        UUID id = solicitations.save(Fixtures.draft(clientId)).getId();
        Solicitation first = solicitations.findById(id).orElseThrow();
        Solicitation second = solicitations.findById(id).orElseThrow();

        first.updateAddress(ADDRESS_SP, TODAY, NOW);
        solicitations.save(first);
        second.updateAddress(Fixtures.ADDRESS_RJ, TODAY, NOW);

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> solicitations.save(second));
    }
}
