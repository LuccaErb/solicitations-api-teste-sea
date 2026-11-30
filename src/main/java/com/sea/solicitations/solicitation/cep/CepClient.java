package com.sea.solicitations.solicitation.cep;

/**
 * Consulta de CEP. É a única interface "de fronteira" do projeto: o CEP é um serviço externo, e
 * a interface permite testar os serviços sem rede (e trocar de provedor sem mexer neles).
 * Implementação: {@link ViaCepClient}.
 */
public interface CepClient {

    /**
     * @param cep apenas dígitos (8)
     * @throws com.sea.solicitations.shared.error.BusinessException CEP_NOT_FOUND ou CEP_SERVICE_UNAVAILABLE
     */
    CepAddress lookup(String cep);

    record CepAddress(String cep, String street, String neighborhood, String city, String state) {
    }
}
