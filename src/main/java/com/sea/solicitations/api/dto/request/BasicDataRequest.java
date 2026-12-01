package com.sea.solicitations.api.dto.request;

import com.sea.solicitations.domain.solicitation.BasicData;
import com.sea.solicitations.domain.solicitation.ServiceType;

import jakarta.validation.constraints.Size;

public record BasicDataRequest(
        ServiceType serviceType,
        @Size(min = 3, max = 80, message = "deve ter entre 3 e 80 caracteres") String title,
        @Size(min = 20, max = 1000, message = "deve ter entre 20 e 1000 caracteres") String description) {

    public BasicDataRequest {
        title = title == null ? null : title.strip();
        description = description == null ? null : description.strip();
    }

    public BasicData toDomain() {
        return new BasicData(serviceType, title, description);
    }
}
