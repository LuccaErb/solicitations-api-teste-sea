package com.sea.solicitations.application.service;

import java.util.Set;

import org.springframework.stereotype.Component;

import com.sea.solicitations.application.search.SearchScope;
import com.sea.solicitations.application.security.AuthenticatedUser;
import com.sea.solicitations.domain.exception.BusinessException;
import com.sea.solicitations.domain.exception.ErrorCode;
import com.sea.solicitations.domain.solicitation.Solicitation;
import com.sea.solicitations.domain.solicitation.SolicitationStatus;

@Component
public class SolicitationAccessPolicy {

    public void assertCanReview(AuthenticatedUser user, Solicitation solicitation) {
        if (user.isAdmin()) {
            return;
        }
        if (!user.isAnalyst()) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ALLOWED);
        }
        if (solicitation.getStatus() == SolicitationStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SOLICITATION_NOT_FOUND);
        }
        if (!user.covers(solicitation.getAddress().state())) {
            throw new BusinessException(ErrorCode.UF_OUT_OF_COVERAGE, solicitation.getAddress().state());
        }
    }

    public SearchScope searchScope(AuthenticatedUser user, String requestedState, SolicitationStatus requestedStatus) {
        if (user.isAdmin()) {
            return SearchScope.unrestricted(requestedState);
        }
        if (!user.isAnalyst()) {
            return SearchScope.nothing();
        }
        Set<String> states = requestedState != null && user.covers(requestedState)
                ? Set.of(requestedState)
                : user.coverageUfs();
        return SearchScope.restrictedTo(states, requestedStatus == SolicitationStatus.DRAFT);
    }
}
