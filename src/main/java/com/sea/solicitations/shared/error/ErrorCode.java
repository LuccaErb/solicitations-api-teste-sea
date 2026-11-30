package com.sea.solicitations.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Catálogo único de erros da API. Cada constante reúne o código exposto no JSON ({@link #name()}),
 * o status HTTP e a mensagem, que pode ter marcadores do {@link String#format} ({@code %s}, {@code %d}).
 *
 * <pre>
 * throw new BusinessException(ErrorCode.EMAIL_ALREADY_REGISTERED);
 * throw new BusinessException(ErrorCode.STEP_LOCKED, currentStep, step);
 * </pre>
 */
public enum ErrorCode {

    // requisição e infraestrutura
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Há campos ou parâmetros inválidos na requisição."),
    MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Corpo da requisição ausente, malformado ou com tipo inválido."),
    INVALID_PARAMETER(HttpStatus.BAD_REQUEST, "Parâmetro inválido ou ausente."),
    INVALID_UF(HttpStatus.BAD_REQUEST, "UF inválida: %s."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Recurso não encontrado."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método HTTP não suportado nesta rota."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use Content-Type: application/json."),
    CONCURRENT_MODIFICATION(HttpStatus.CONFLICT, "O registro foi alterado por outra operação. Recarregue e tente novamente."),
    DATA_INTEGRITY_VIOLATION(HttpStatus.CONFLICT, "Operação viola uma restrição de dados."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erro inesperado. Tente novamente mais tarde."),

    // autenticação e acesso
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Token ausente, inválido ou expirado."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos."),
    TOKEN_USER_NOT_FOUND(HttpStatus.UNAUTHORIZED, "Usuário do token não existe mais."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Seu perfil não tem permissão para este recurso."),

    // identity
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "E-mail já cadastrado."),
    INVALID_ROLE(HttpStatus.BAD_REQUEST, "ADMIN cria apenas ANALYST ou ADMIN. Clientes se cadastram em /auth/register."),
    COVERAGE_ONLY_FOR_ANALYSTS(HttpStatus.CONFLICT, "Apenas usuários ANALYST possuem UFs de cobertura."),
    INVALID_COVERAGE(HttpStatus.BAD_REQUEST, "Há UFs inválidas no coverage."),
    ANALYST_COVERAGE_REQUIRED(HttpStatus.BAD_REQUEST, "Um ANALYST precisa atender ao menos uma UF (coverageUfs)."),

    // solicitation: etapas e fluxo de status
    SOLICITATION_NOT_FOUND(HttpStatus.NOT_FOUND, "Solicitação não encontrada."),
    SOLICITATION_NOT_EDITABLE(HttpStatus.CONFLICT,
            "Somente solicitações em DRAFT podem ser alteradas ou submetidas (status atual: %s)."),
    STEP_LOCKED(HttpStatus.CONFLICT, "Conclua a etapa %d antes de preencher a etapa %d."),
    SUBMISSION_INCOMPLETE(HttpStatus.UNPROCESSABLE_ENTITY,
            "A solicitação não pode ser submetida. Etapas com pendências: %s."),
    INVALID_STATUS_TRANSITION(HttpStatus.CONFLICT, "Transição de status inválida: %s → %s."),
    REVIEW_ASSIGNED_TO_ANOTHER_ANALYST(HttpStatus.CONFLICT, "Esta solicitação está em análise por outro analista."),
    REVIEW_NOT_ALLOWED(HttpStatus.FORBIDDEN, "Apenas analistas e administradores podem avaliar solicitações."),
    UF_OUT_OF_COVERAGE(HttpStatus.FORBIDDEN, "A UF %s não está no seu coverage."),

    // solicitation: CEP e busca
    CEP_NOT_FOUND(HttpStatus.UNPROCESSABLE_ENTITY, "CEP %s não encontrado. A etapa 2 não foi concluída."),
    CEP_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE,
            "Serviço de CEP indisponível no momento. A etapa 2 não foi concluída; tente novamente."),
    INVALID_DATE_RANGE(HttpStatus.BAD_REQUEST, "dateFrom não pode ser posterior a dateTo."),
    INVALID_SORT_FIELD(HttpStatus.BAD_REQUEST, "Campo de ordenação inválido. Use um de: %s."),
    INVALID_SORT_DIRECTION(HttpStatus.BAD_REQUEST, "Direção de ordenação deve ser asc ou desc.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message(Object... args) {
        return args.length == 0 ? message : String.format(message, args);
    }
}
