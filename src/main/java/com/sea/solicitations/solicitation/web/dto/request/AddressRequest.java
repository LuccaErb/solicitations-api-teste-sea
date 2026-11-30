package com.sea.solicitations.solicitation.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Etapa 2. O CEP é obrigatório porque é ele que pré-preenche rua, bairro, cidade e UF
 * (via ViaCEP). Número pode ficar para depois (rascunho), mas é exigido para concluir a etapa.
 */
public record AddressRequest(
        @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "deve estar no formato 00000-000 ou 00000000") String cep,
        @Size(min = 1, max = 20, message = "deve ter entre 1 e 20 caracteres")
        @Pattern(regexp = "[0-9A-Za-z/ -]+", message = "aceita apenas letras, números, espaço, '/' e '-' (ex.: 12A)") String number,
        @Size(max = 120, message = "deve ter no máximo 120 caracteres") String complement) {

    public AddressRequest {
        cep = cep == null ? null : cep.strip();
        number = number == null ? null : number.strip();
        complement = complement == null ? null : complement.strip();
    }
}
