package com.sea.solicitations.domain;

import java.util.Locale;
import java.util.Set;

public final class BrazilianStates {

    public static final Set<String> ALL = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA",
            "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private BrazilianStates() {
    }

    public static String normalize(String uf) {
        if (uf == null) {
            return null;
        }
        String upper = uf.trim().toUpperCase(Locale.ROOT);
        return ALL.contains(upper) ? upper : null;
    }
}
