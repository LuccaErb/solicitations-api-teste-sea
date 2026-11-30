package com.sea.solicitations.solicitation.service;

import com.sea.solicitations.solicitation.model.Solicitation;

/**
 * Publicado pelos casos de uso sempre que uma solicitação é criada ou alterada. O
 * {@code SolicitationIndexer} escuta e indexa somente após o commit.
 */
public record SolicitationChangedEvent(Solicitation solicitation) {
}
