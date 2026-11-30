package com.sea.solicitations.solicitation.search;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface SolicitationDocumentRepository extends ElasticsearchRepository<SolicitationDocument, String> {
}
