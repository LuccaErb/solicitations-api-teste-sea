package com.sea.solicitations.solicitation.search;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.sea.solicitations.solicitation.service.SolicitationChangedEvent;

/**
 * Mantém o índice do Elasticsearch em dia. Indexa somente APÓS o commit no PostgreSQL: nunca
 * indexamos um estado que sofreu rollback. Se o Elasticsearch estiver fora, a operação de negócio
 * não falha: o erro é logado e a próxima alteração da solicitação a reindexa.
 */
@Component
class SolicitationIndexer {

    private static final Logger log = LoggerFactory.getLogger(SolicitationIndexer.class);

    private final SolicitationDocumentRepository documents;

    SolicitationIndexer(SolicitationDocumentRepository documents) {
        this.documents = documents;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSolicitationChanged(SolicitationChangedEvent event) {
        try {
            documents.save(SolicitationDocument.from(event.solicitation()));
        } catch (RuntimeException e) {
            log.error("Falha ao indexar a solicitação {} no Elasticsearch", event.solicitation().getId(), e);
        }
    }
}
