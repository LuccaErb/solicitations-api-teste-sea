package com.sea.solicitations.shared.error;

import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** O catálogo de erros é o contrato da API: todo código tem status e mensagem. */
class ErrorCatalogTest {

    @Test
    void everyCodeHasStatusAndMessage() {
        for (ErrorCode code : ErrorCode.values()) {
            assertNotNull(code.status(), code.name());
            assertFalse(code.message().isBlank(), code.name());
        }
    }

    @Test
    void messageTemplatesAreFilledWithArguments() {
        assertEquals("Conclua a etapa 1 antes de preencher a etapa 3.", ErrorCode.STEP_LOCKED.message(1, 3));
        assertEquals("E-mail já cadastrado.", ErrorCode.EMAIL_ALREADY_REGISTERED.message());
    }

    @Test
    void exceptionsExposeCodeStatusAndMessageFromTheCatalog() {
        BusinessException ex = new BusinessException(ErrorCode.UF_OUT_OF_COVERAGE, "RJ");
        assertEquals("UF_OUT_OF_COVERAGE", ex.getError().name());
        assertEquals(HttpStatus.FORBIDDEN, ex.getError().status());
        assertEquals("A UF RJ não está no seu coverage.", ex.getMessage());
        assertTrue(ex.getIssues().isEmpty());

        BusinessException withIssues = new BusinessException(ErrorCode.INVALID_COVERAGE,
                List.of(FieldIssue.of("coverageUfs", "UF inválida: XX.")));
        assertEquals(1, withIssues.getIssues().size());
    }
}
