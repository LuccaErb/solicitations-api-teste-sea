package com.sea.solicitations.solicitation.service;

import com.sea.solicitations.shared.error.ErrorCode;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.AuthenticatedUser;
import com.sea.solicitations.solicitation.model.Solicitation;
import com.sea.solicitations.solicitation.model.SolicitationStatus;

/**
 * Único lugar com a regra "quem vê o quê" na área do analista, usada no detalhe/ações e na busca:
 * <ul>
 *   <li>ADMIN vê tudo;</li>
 *   <li>ANALYST só vê solicitações não-rascunho das UFs do seu coverage — que vêm sempre do
 *       usuário logado, nunca da requisição.</li>
 * </ul>
 */
@Component
public class SolicitationAccessPolicy {

    /** Detalhe, início de análise e decisão de uma solicitação específica. */
    public void assertCanReview(AuthenticatedUser user, Solicitation solicitation) {
        if (user.isAdmin()) {
            return;
        }
        if (!user.isAnalyst()) {
            throw new BusinessException(ErrorCode.REVIEW_NOT_ALLOWED);
        }
        if (solicitation.getStatus() == SolicitationStatus.DRAFT) {
            throw new BusinessException(ErrorCode.SOLICITATION_NOT_FOUND); // rascunho é privado do cliente
        }
        if (!user.covers(solicitation.getAddress().state())) {
            throw new BusinessException(ErrorCode.UF_OUT_OF_COVERAGE, solicitation.getAddress().state());
        }
    }

    /**
     * Escopo de uma busca. Para ANALYST, o filtro de UF é FORÇADO ao coverage: uma UF do coverage
     * restringe a busca a ela; uma UF fora do coverage é ignorada e valem todas as UFs dele. Nunca
     * aparecem dados de outra UF.
     */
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
