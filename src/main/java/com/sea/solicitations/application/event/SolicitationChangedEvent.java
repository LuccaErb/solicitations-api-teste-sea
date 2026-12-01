package com.sea.solicitations.application.event;

import com.sea.solicitations.domain.solicitation.Solicitation;

public record SolicitationChangedEvent(Solicitation solicitation) {
}
