package com.sea.solicitations.solicitation.search;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.solicitation.model.SolicitationStatus;
import com.sea.solicitations.solicitation.service.SearchScope;
import com.sea.solicitations.solicitation.service.SolicitationAccessPolicy;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.JsonData;

/**
 * Busca no Elasticsearch com texto livre, filtros e paginação.
 * <ul>
 *   <li>o escopo de UF (forçado ao coverage do analista) vem da {@link SolicitationAccessPolicy};</li>
 *   <li>texto livre → multi_match com fuzziness (título peso 3, cidade 2, descrição, bairro);</li>
 *   <li>filtros exatos → {@code bool.filter} (não afetam score e são cacheáveis).</li>
 * </ul>
 */
@Service
public class SolicitationSearchService {

    private static final Map<SearchSort.Field, String> SORT_FIELDS = Map.of(
            SearchSort.Field.CREATED_AT, "createdAt",
            SearchSort.Field.SUBMITTED_AT, "submittedAt",
            SearchSort.Field.UPDATED_AT, "updatedAt",
            SearchSort.Field.PRIORITY, "priorityRank",
            SearchSort.Field.ESTIMATED_VALUE, "estimatedValue",
            SearchSort.Field.PREFERRED_DATE, "preferredDate",
            SearchSort.Field.TITLE, "title.keyword");

    private final ElasticsearchOperations operations;
    private final SolicitationAccessPolicy accessPolicy;
    private final Clock clock;

    public SolicitationSearchService(ElasticsearchOperations operations, SolicitationAccessPolicy accessPolicy,
                                     Clock clock) {
        this.operations = operations;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    public Page<SolicitationSummary> search(AuthenticatedUser user, SearchFilter filter, Pageable pageable,
                                            String sort) {
        SearchSort searchSort = SearchSort.parse(sort, filter.hasText());
        SearchScope scope = accessPolicy.searchScope(user, filter.state(), filter.status());
        if (scope.matchesNothing()) {
            return Page.empty(pageable);
        }
        NativeQuery query = NativeQuery.builder()
                .withQuery(buildQuery(filter, scope))
                .withPageable(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), toSort(searchSort)))
                .withTrackTotalHits(true)
                .build();
        return toPage(operations.search(query, SolicitationDocument.class), pageable);
    }

    private Query buildQuery(SearchFilter filter, SearchScope scope) {
        BoolQuery.Builder bool = new BoolQuery.Builder();
        addFreeText(bool, filter);
        addScope(bool, scope);
        addTerm(bool, "status", filter.status());
        addTerm(bool, "serviceType", filter.serviceType());
        addTerm(bool, "priority", filter.priority());
        addCreatedAtRange(bool, filter);
        BoolQuery built = bool.build();
        return Query.of(q -> q.bool(built));
    }

    /** Texto livre tolerante a erros de digitação; o título pesa mais que a cidade, que pesa mais que o resto. */
    private static void addFreeText(BoolQuery.Builder bool, SearchFilter filter) {
        if (filter.hasText()) {
            bool.must(m -> m.multiMatch(mm -> mm
                    .query(filter.text())
                    .fields("title^3", "city^2", "description", "neighborhood")
                    .fuzziness("AUTO")));
        }
    }

    /** UFs permitidas pela política de acesso e, para analistas, nada de rascunho. */
    private static void addScope(BoolQuery.Builder bool, SearchScope scope) {
        if (scope.states() != null) {
            List<FieldValue> ufs = scope.states().stream().map(FieldValue::of).toList();
            bool.filter(f -> f.terms(t -> t.field("state").terms(v -> v.value(ufs))));
        }
        if (scope.excludeDrafts()) {
            bool.mustNot(m -> m.term(t -> t.field("status").value(SolicitationStatus.DRAFT.name())));
        }
    }

    private static void addTerm(BoolQuery.Builder bool, String field, Enum<?> value) {
        if (value != null) {
            bool.filter(f -> f.term(t -> t.field(field).value(value.name())));
        }
    }

    /** Período de criação, inclusive nas duas pontas, no fuso da aplicação. */
    private void addCreatedAtRange(BoolQuery.Builder bool, SearchFilter filter) {
        Instant from = startOfDay(filter.dateFrom());
        Instant toExclusive = filter.dateTo() == null ? null : startOfDay(filter.dateTo().plusDays(1));
        if (from == null && toExclusive == null) {
            return;
        }
        bool.filter(f -> f.range(r -> {
            r.field("createdAt");
            if (from != null) {
                r.gte(JsonData.of(from.toString()));
            }
            if (toExclusive != null) {
                r.lt(JsonData.of(toExclusive.toString()));
            }
            return r;
        }));
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay(clock.getZone()).toInstant();
    }

    private static Page<SolicitationSummary> toPage(SearchHits<SolicitationDocument> hits, Pageable pageable) {
        List<SolicitationSummary> items = hits.getSearchHits().stream()
                .map(hit -> hit.getContent().toSummary(hit.getScore()))
                .toList();
        return new PageImpl<>(items, pageable, hits.getTotalHits());
    }

    private static Sort toSort(SearchSort sort) {
        if (sort.field() == SearchSort.Field.RELEVANCE) {
            return Sort.unsorted(); // ordem padrão do Elasticsearch: _score
        }
        return Sort.by(sort.ascending() ? Sort.Direction.ASC : Sort.Direction.DESC, SORT_FIELDS.get(sort.field()));
    }
}
