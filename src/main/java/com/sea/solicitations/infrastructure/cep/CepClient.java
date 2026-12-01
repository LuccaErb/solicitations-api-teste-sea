package com.sea.solicitations.infrastructure.cep;

public interface CepClient {

    CepAddress lookup(String cep);

    record CepAddress(String cep, String street, String neighborhood, String city, String state) {
    }
}
