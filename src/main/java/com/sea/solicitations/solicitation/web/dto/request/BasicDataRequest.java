package com.sea.solicitations.solicitation.web.dto.request;

import com.sea.solicitations.solicitation.model.BasicData;
import com.sea.solicitations.solicitation.model.ServiceType;

import jakarta.validation.constraints.Size;

/**
 * Etapa 1. Campos opcionais para permitir rascunho parcial; o que vier é validado no formato
 * (com trim). A obrigatoriedade é verificada pelo domínio na conclusão da etapa e no submit.
 */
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
