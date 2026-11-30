package com.sea.solicitations.solicitation.model;

public enum Priority {
    LOW(1),
    MEDIUM(2),
    HIGH(3);

    private final int rank;

    Priority(int rank) {
        this.rank = rank;
    }

    /** Usado para ordenar por prioridade no Elasticsearch (ordem semântica, não alfabética). */
    public int rank() {
        return rank;
    }
}
