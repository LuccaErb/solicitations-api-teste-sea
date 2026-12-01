package com.sea.solicitations.application.search;

import java.util.Set;

public record SearchScope(Set<String> states, boolean excludeDrafts, boolean matchesNothing) {

    public static SearchScope unrestricted(String requestedState) {
        return new SearchScope(requestedState == null ? null : Set.of(requestedState), false, false);
    }

    public static SearchScope restrictedTo(Set<String> states, boolean matchesNothing) {
        return new SearchScope(Set.copyOf(states), true, matchesNothing || states.isEmpty());
    }

    public static SearchScope nothing() {
        return new SearchScope(Set.of(), true, true);
    }
}
