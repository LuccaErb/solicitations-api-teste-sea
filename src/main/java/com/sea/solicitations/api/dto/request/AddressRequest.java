package com.sea.solicitations.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank @Pattern(regexp = "\\d{5}-?\\d{3}", message = "must match 00000-000 or 00000000") String cep,
        @Size(min = 1, max = 20, message = "size must be between 1 and 20")
        @Pattern(regexp = "[0-9A-Za-z/ -]+", message = "accepts only letters, digits, space, '/' and '-' (e.g. 12A)") String number,
        @Size(max = 120, message = "size must be at most 120") String complement) {

    public AddressRequest {
        cep = cep == null ? null : cep.strip();
        number = number == null ? null : number.strip();
        complement = complement == null ? null : complement.strip();
    }
}
