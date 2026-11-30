package com.sea.solicitations.solicitation.service;

import java.util.Set;

/**
 * Resultado da regra de visibilidade para uma busca: o que o usuário pode ver. Só dados —
 * quem calcula é {@link SolicitationAccessPolicy#searchScope}.
 *
 * @param states         UFs permitidas; {@code null} = sem restrição de UF (ADMIN)
 * @param excludeDrafts  se DRAFT deve ser excluído
 * @param matchesNothing o escopo é vazio: nem é preciso consultar o índice
 */
public record SearchScope(Set<String> states, boolean excludeDrafts, boolean matchesNothing) {

    static SearchScope unrestricted(String requestedState) {
        return new SearchScope(requestedState == null ? null : Set.of(requestedState), false, false);
    }

    static SearchScope restrictedTo(Set<String> states, boolean matchesNothing) {
        return new SearchScope(Set.copyOf(states), true, matchesNothing || states.isEmpty());
    }

    static SearchScope nothing() {
        return new SearchScope(Set.of(), true, true);
    }
}
