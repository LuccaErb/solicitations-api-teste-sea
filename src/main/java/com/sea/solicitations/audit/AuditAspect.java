package com.sea.solicitations.audit;

import java.lang.reflect.Method;
import java.time.Clock;
import java.util.UUID;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.Ordered;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import com.sea.solicitations.shared.error.BusinessException;
import com.sea.solicitations.shared.security.JwtProperties;

/**
 * Intercepta métodos anotados com {@link Audit} e registra quem fez o quê, em qual alvo,
 * com qual resultado e quanto tempo levou. Roda por fora da transação de negócio (maior
 * precedência): quando grava, essa transação já terminou, então o registro vai numa transação
 * própria do repositório e uma falha com rollback continua na trilha.
 * Falhas da auditoria nunca quebram a operação de negócio.
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    private final AuditLogRepository auditLogs;
    private final Clock clock;
    private final ExpressionParser parser = new SpelExpressionParser();
    private final ParameterNameDiscoverer parameterNames = new DefaultParameterNameDiscoverer();

    public AuditAspect(AuditLogRepository auditLogs, Clock clock) {
        this.auditLogs = auditLogs;
        this.clock = clock;
    }

    /**
     * O {@code @Audit} é lido da assinatura do método, e não recebido como parâmetro do advice
     * ({@code @annotation(audit)}): com {@code HIGHEST_PRECEDENCE}, este aspecto roda antes do
     * interceptor que expõe o binding de argumentos do Spring AOP, e o binding falharia.
     */
    @Around("@annotation(com.sea.solicitations.audit.Audit)")
    public Object audit(ProceedingJoinPoint joinPoint) throws Throwable {
        Audit audit = ((MethodSignature) joinPoint.getSignature()).getMethod().getAnnotation(Audit.class);
        long start = System.nanoTime();
        Object result = null;
        Throwable failure = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable t) {
            failure = t;
            throw t;
        } finally {
            record(joinPoint, audit, result, failure, (System.nanoTime() - start) / 1_000_000);
        }
    }

    private void record(ProceedingJoinPoint joinPoint, Audit audit, Object result, Throwable failure, long durationMs) {
        try {
            AuditLog.Outcome outcome = failure == null ? AuditLog.Outcome.SUCCESS : AuditLog.Outcome.FAILURE;
            Actor actor = currentActor();
            String targetId = resolveTargetId(joinPoint, audit, result);
            String errorCode = failure == null ? null : errorCode(failure);

            auditLogs.save(new AuditLog(clock.instant(), actor.id(), actor.role(), audit.action(),
                    emptyToNull(audit.targetType()), targetId, outcome, errorCode, durationMs));

            log.info("audit action={} outcome={} actor={} role={} target={}:{} error={} durationMs={}",
                    audit.action(), outcome, actor.id(), actor.role(), audit.targetType(), targetId, errorCode, durationMs);
        } catch (RuntimeException e) {
            log.error("Falha ao registrar auditoria da ação {}", audit.action(), e);
        }
    }

    private String resolveTargetId(ProceedingJoinPoint joinPoint, Audit audit, Object result) {
        if (audit.targetId().isBlank()) {
            return null;
        }
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        MethodBasedEvaluationContext context =
                new MethodBasedEvaluationContext(joinPoint.getTarget(), method, joinPoint.getArgs(), parameterNames);
        context.setVariable("result", result);
        Object value = parser.parseExpression(audit.targetId()).getValue(context);
        return value == null ? null : value.toString();
    }

    private static Actor currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            UUID id;
            try {
                id = UUID.fromString(jwtAuth.getName());
            } catch (IllegalArgumentException e) {
                id = null;
            }
            return new Actor(id, jwtAuth.getToken().getClaimAsString(JwtProperties.ROLE_CLAIM));
        }
        return new Actor(null, "ANONYMOUS");
    }

    private static String errorCode(Throwable failure) {
        if (failure instanceof BusinessException be) {
            return be.getError().name();
        }
        return failure.getClass().getSimpleName();
    }

    private static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private record Actor(UUID id, String role) {
    }
}
