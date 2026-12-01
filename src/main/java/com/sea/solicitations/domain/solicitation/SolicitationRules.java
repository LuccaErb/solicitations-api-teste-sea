package com.sea.solicitations.domain.solicitation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.exception.FieldIssue;

public final class SolicitationRules {

    public static final int STEP_BASIC_DATA = 1;
    public static final int STEP_ADDRESS = 2;
    public static final int STEP_CONFIRMATION = 3;
    public static final int ALL_STEPS_COMPLETE = 4;

    public static final BigDecimal HIGH_PRIORITY_MIN_VALUE = new BigDecimal("100");

    private SolicitationRules() {
    }

    public static List<FieldIssue> validate(Solicitation s, LocalDate today) {
        List<FieldIssue> issues = new ArrayList<>();
        issues.addAll(basicData(s.getBasicData()));
        issues.addAll(address(s.getAddress()));
        issues.addAll(confirmation(s.getConfirmation(), today));
        return issues;
    }

    static void assertComplete(Solicitation s, LocalDate today) {
        List<FieldIssue> issues = validate(s, today);
        if (!issues.isEmpty()) {
            String steps = issues.stream().map(i -> String.valueOf(i.step())).distinct().sorted()
                    .collect(Collectors.joining(", "));
            throw new BusinessException(ErrorCode.SUBMISSION_INCOMPLETE, issues, steps);
        }
    }

    public static int firstIncompleteStep(Solicitation s, LocalDate today) {
        if (!basicData(s.getBasicData()).isEmpty()) {
            return STEP_BASIC_DATA;
        }
        if (!address(s.getAddress()).isEmpty()) {
            return STEP_ADDRESS;
        }
        if (!confirmation(s.getConfirmation(), today).isEmpty()) {
            return STEP_CONFIRMATION;
        }
        return ALL_STEPS_COMPLETE;
    }

    static List<FieldIssue> basicData(BasicData data) {
        List<FieldIssue> issues = new ArrayList<>();
        if (data.serviceType() == null) {
            issues.add(issue(STEP_BASIC_DATA, "serviceType", "Tipo de serviço é obrigatório."));
        }
        lengthBetween(issues, STEP_BASIC_DATA, "title", data.title(), 3, 80, "Título");
        lengthBetween(issues, STEP_BASIC_DATA, "description", data.description(), 20, 1000, "Descrição");
        return issues;
    }

    static List<FieldIssue> address(Address address) {
        List<FieldIssue> issues = new ArrayList<>();
        if (isBlank(address.cep())) {
            issues.add(issue(STEP_ADDRESS, "cep", "CEP é obrigatório."));
            return issues;
        }
        if (isBlank(address.city()) || isBlank(address.state())) {
            issues.add(issue(STEP_ADDRESS, "cep", "CEP não foi validado no serviço de CEP."));
        }
        lengthBetween(issues, STEP_ADDRESS, "number", address.number(), 1, 20, "Número");
        return issues;
    }

    static List<FieldIssue> confirmation(Confirmation c, LocalDate today) {
        List<FieldIssue> issues = new ArrayList<>();
        if (c.priority() == null) {
            issues.add(issue(STEP_CONFIRMATION, "priority", "Prioridade é obrigatória."));
        }
        preferredDateIssue(c.preferredDate(), today).ifPresent(issues::add);
        estimatedValueIssue(c.estimatedValue(), c.priority()).ifPresent(issues::add);
        if (!c.termsAccepted()) {
            issues.add(issue(STEP_CONFIRMATION, "termsAccepted", "É necessário aceitar os termos."));
        }
        return issues;
    }

    private static Optional<FieldIssue> preferredDateIssue(LocalDate date, LocalDate today) {
        if (date == null) {
            return Optional.of(issue(STEP_CONFIRMATION, "preferredDate", "Data preferencial é obrigatória."));
        }
        if (date.isBefore(today)) {
            return Optional.of(issue(STEP_CONFIRMATION, "preferredDate", "Data preferencial não pode estar no passado."));
        }
        return Optional.empty();
    }

    private static Optional<FieldIssue> estimatedValueIssue(BigDecimal value, Priority priority) {
        if (value == null) {
            return Optional.of(issue(STEP_CONFIRMATION, "estimatedValue", "Valor estimado é obrigatório."));
        }
        if (value.signum() < 0) {
            return Optional.of(issue(STEP_CONFIRMATION, "estimatedValue", "Valor estimado deve ser maior ou igual a 0."));
        }
        if (priority == Priority.HIGH && value.compareTo(HIGH_PRIORITY_MIN_VALUE) < 0) {
            return Optional.of(issue(STEP_CONFIRMATION, "estimatedValue",
                    "Para prioridade HIGH o valor estimado deve ser maior ou igual a 100."));
        }
        return Optional.empty();
    }

    private static void lengthBetween(List<FieldIssue> issues, int step, String field, String value,
                                      int min, int max, String label) {
        if (isBlank(value)) {
            issues.add(issue(step, field, label + " é obrigatório."));
            return;
        }
        int length = value.trim().length();
        if (length < min || length > max) {
            issues.add(issue(step, field, label + " deve ter entre " + min + " e " + max + " caracteres."));
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static FieldIssue issue(int step, String field, String message) {
        return new FieldIssue(field, message, step);
    }
}
