package com.sea.solicitations.domain.solicitation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

@Embeddable
public record BasicData(
        @Enumerated(EnumType.STRING) @Column(name = "service_type", length = 20) ServiceType serviceType,
        @Column(name = "title", length = 80) String title,
        @Column(name = "description", length = 1000) String description) {

    public static final BasicData EMPTY = new BasicData(null, null, null);
}
