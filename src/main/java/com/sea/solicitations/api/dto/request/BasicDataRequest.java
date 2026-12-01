package com.sea.solicitations.api.dto.request;

import com.sea.solicitations.domain.solicitation.BasicData;
import com.sea.solicitations.domain.solicitation.ServiceType;

import jakarta.validation.constraints.Size;

public record BasicDataRequest(
        ServiceType serviceType,
        @Size(min = 3, max = 80, message = "size must be between 3 and 80") String title,
        @Size(min = 20, max = 1000, message = "size must be between 20 and 1000") String description) {

    public BasicDataRequest {
        title = title == null ? null : title.strip();
        description = description == null ? null : description.strip();
    }

    public BasicData toDomain() {
        return new BasicData(serviceType, title, description);
    }
}
