package com.sea.solicitations.infrastructure.cep;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.exception.FieldIssue;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Component
class ViaCepClient implements CepClient {

    private static final Logger log = LoggerFactory.getLogger(ViaCepClient.class);

    private final RestClient restClient;

    ViaCepClient(RestClient.Builder builder, ViaCepProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) properties.timeout().toMillis());
        requestFactory.setReadTimeout((int) properties.timeout().toMillis());
        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ViaCepResponse(String logradouro, String bairro, String localidade, String uf, Object erro) {

        boolean notFound() {
            return (erro != null && Boolean.parseBoolean(String.valueOf(erro))) || uf == null || uf.isBlank();
        }
    }

    @Override
    public CepAddress lookup(String cep) {
        ViaCepResponse response;
        try {
            response = restClient.get().uri("/{cep}/json/", cep).retrieve().body(ViaCepResponse.class);
        } catch (HttpClientErrorException e) {
            throw notFound(cep);
        } catch (RestClientException e) {
            log.warn("Falha ao consultar ViaCEP para {}: {}", cep, e.getMessage());
            throw new BusinessException(ErrorCode.CEP_SERVICE_UNAVAILABLE);
        }
        if (response == null || response.notFound()) {
            throw notFound(cep);
        }
        return new CepAddress(cep, blankToNull(response.logradouro()), blankToNull(response.bairro()),
                response.localidade(), response.uf().toUpperCase(Locale.ROOT));
    }

    private static BusinessException notFound(String cep) {
        return new BusinessException(ErrorCode.CEP_NOT_FOUND,
                List.of(new FieldIssue("cep", "CEP inexistente no ViaCEP.", 2)), cep);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
