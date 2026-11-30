package com.sea.solicitations.solicitation.search;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.DateFormat;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.InnerField;
import org.springframework.data.elasticsearch.annotations.MultiField;

import com.sea.solicitations.solicitation.model.Address;
import com.sea.solicitations.solicitation.model.BasicData;
import com.sea.solicitations.solicitation.model.Confirmation;
import com.sea.solicitations.solicitation.model.Priority;
import com.sea.solicitations.solicitation.model.ServiceType;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.model.SolicitationStatus;

/**
 * Projeção de leitura da solicitação no Elasticsearch. O PostgreSQL é a fonte da verdade: o
 * documento é regravado inteiro a cada alteração ({@link SolicitationIndexer}). O Spring Data lê e
 * escreve os campos direto (acesso por campo), por isso não há getters nem setters.
 * Os nomes dos campos são referenciados em {@link SolicitationSearchService}.
 *
 * Textos livres usam o analisador "brazilian" (stemming/stopwords em português) e têm
 * sub-campo keyword para ordenação exata.
 */
@Document(indexName = "solicitations")
public class SolicitationDocument {

    @Id
    private String id;

    @Field(type = FieldType.Keyword)
    private String clientId;

    @Field(type = FieldType.Keyword)
    private String status;

    @Field(type = FieldType.Keyword)
    private String serviceType;

    @Field(type = FieldType.Keyword)
    private String priority;

    @Field(type = FieldType.Integer)
    private Integer priorityRank;

    @MultiField(mainField = @Field(type = FieldType.Text, analyzer = "brazilian"),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private String title;

    @Field(type = FieldType.Text, analyzer = "brazilian")
    private String description;

    @Field(type = FieldType.Keyword)
    private String cep;

    @MultiField(mainField = @Field(type = FieldType.Text, analyzer = "brazilian"),
            otherFields = @InnerField(suffix = "keyword", type = FieldType.Keyword))
    private String city;

    @Field(type = FieldType.Text, analyzer = "brazilian")
    private String neighborhood;

    @Field(type = FieldType.Keyword)
    private String state;

    @Field(type = FieldType.Double)
    private Double estimatedValue;

    @Field(type = FieldType.Date, format = DateFormat.date)
    private LocalDate preferredDate;

    @Field(type = FieldType.Integer)
    private Integer currentStep;

    @Field(type = FieldType.Keyword)
    private String reviewerId;

    @Field(type = FieldType.Date)
    private Instant createdAt;

    @Field(type = FieldType.Date)
    private Instant updatedAt;

    @Field(type = FieldType.Date)
    private Instant submittedAt;

    @Field(type = FieldType.Date)
    private Instant decidedAt;

    static SolicitationDocument from(Solicitation s) {
        SolicitationDocument d = new SolicitationDocument();
        d.id = s.getId().toString();
        d.clientId = s.getClientId().toString();
        d.status = s.getStatus().name();
        d.currentStep = s.getCurrentStep();
        d.reviewerId = Objects.toString(s.getReview().reviewerId(), null);
        d.copyBasicData(s.getBasicData());
        d.copyAddress(s.getAddress());
        d.copyConfirmation(s.getConfirmation());
        d.copyDates(s);
        return d;
    }

    private void copyBasicData(BasicData b) {
        serviceType = name(b.serviceType());
        title = b.title();
        description = b.description();
    }

    private void copyAddress(Address a) {
        cep = a.cep();
        city = a.city();
        neighborhood = a.neighborhood();
        state = a.state();
    }

    private void copyConfirmation(Confirmation c) {
        priority = name(c.priority());
        priorityRank = c.priority() == null ? null : c.priority().rank();
        estimatedValue = c.estimatedValue() == null ? null : c.estimatedValue().doubleValue();
        preferredDate = c.preferredDate();
    }

    private void copyDates(Solicitation s) {
        createdAt = s.getCreatedAt();
        updatedAt = s.getUpdatedAt();
        submittedAt = s.getSubmittedAt();
        decidedAt = s.getReview().decidedAt();
    }

    SolicitationSummary toSummary(float score) {
        return new SolicitationSummary(UUID.fromString(id), UUID.fromString(clientId),
                SolicitationStatus.valueOf(status),
                serviceType == null ? null : ServiceType.valueOf(serviceType),
                priority == null ? null : Priority.valueOf(priority),
                title, city, state,
                estimatedValue == null ? null : BigDecimal.valueOf(estimatedValue),
                preferredDate, createdAt, submittedAt, Float.isNaN(score) ? null : score);
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }
}
