package com.sea.solicitations.shared;

import java.util.Locale;
import java.util.Set;

/** As 27 UFs brasileiras: valida coverage de analistas e o filtro de UF da busca. */
public final class BrazilianStates {

    public static final Set<String> ALL = Set.of(
            "AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG", "PA",
            "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private BrazilianStates() {
    }

    /** Normaliza para maiúsculas e retorna null se não for uma UF válida. */
    public static String normalize(String uf) {
        if (uf == null) {
            return null;
        }
        String upper = uf.trim().toUpperCase(Locale.ROOT);
        return ALL.contains(upper) ? upper : null;
    }
}
