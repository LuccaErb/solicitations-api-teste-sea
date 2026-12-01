package com.sea.solicitations.infrastructure.search;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import lombok.RequiredArgsConstructor;

import com.sea.solicitations.application.event.SolicitationChangedEvent;

@Component
@RequiredArgsConstructor
class SolicitationIndexer {

    private static final Logger log = LoggerFactory.getLogger(SolicitationIndexer.class);

    private final SolicitationDocumentRepository documents;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onSolicitationChanged(SolicitationChangedEvent event) {
        try {
            documents.save(SolicitationDocument.from(event.solicitation()));
        } catch (RuntimeException e) {
            log.error("Falha ao indexar a solicitação {} no Elasticsearch", event.solicitation().getId(), e);
        }
    }
}
