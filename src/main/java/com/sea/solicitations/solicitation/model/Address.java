package com.sea.solicitations.solicitation.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Etapa 2. Rua, bairro, cidade e UF vêm do serviço de CEP; o cliente informa número e complemento. */
@Embeddable
public record Address(
        @Column(name = "cep", length = 8) String cep,
        @Column(name = "street", length = 200) String street,
        @Column(name = "neighborhood", length = 120) String neighborhood,
        @Column(name = "city", length = 120) String city,
        @Column(name = "state", length = 2) String state,
        @Column(name = "address_number", length = 20) String number,
        @Column(name = "complement", length = 120) String complement) {

    public static final Address EMPTY = new Address(null, null, null, null, null, null, null);
}
