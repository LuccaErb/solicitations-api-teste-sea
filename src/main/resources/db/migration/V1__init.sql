-- Usuários e perfis
create table users (
    id            uuid primary key,
    name          varchar(120) not null,
    email         varchar(160) not null,
    password_hash varchar(100) not null,
    role          varchar(20)  not null check (role in ('CLIENT', 'ANALYST', 'ADMIN')),
    created_at    timestamptz  not null,
    updated_at    timestamptz  not null
);
create unique index ux_users_email on users (lower(email));

-- UFs atendidas por cada analista
create table user_coverage_ufs (
    user_id uuid       not null references users (id) on delete cascade,
    uf      varchar(2) not null,
    primary key (user_id, uf)
);

-- Solicitações de atendimento (as 3 etapas ficam na mesma linha: rascunho parcial é só colunas nulas)
create table solicitations (
    id               uuid primary key,
    client_id        uuid         not null references users (id),
    status           varchar(20)  not null check (status in ('DRAFT', 'SUBMITTED', 'IN_REVIEW', 'APPROVED', 'REJECTED')),
    current_step     integer      not null check (current_step between 1 and 4),
    -- etapa 1
    service_type     varchar(20),
    title            varchar(80),
    description      varchar(1000),
    -- etapa 2
    cep              varchar(8),
    street           varchar(200),
    neighborhood     varchar(120),
    city             varchar(120),
    state            varchar(2),
    address_number   varchar(20),
    complement       varchar(120),
    -- etapa 3
    priority         varchar(10),
    preferred_date   date,
    estimated_value  numeric(15, 2) check (estimated_value >= 0),
    terms_accepted   boolean      not null default false,
    -- análise
    reviewer_id      uuid references users (id),
    decision_comment varchar(1000),
    submitted_at     timestamptz,
    review_started_at timestamptz,
    decided_at       timestamptz,
    created_at       timestamptz  not null,
    updated_at       timestamptz  not null,
    version          bigint       not null default 0
);
create index ix_solicitations_client on solicitations (client_id, created_at desc);
create index ix_solicitations_status_state on solicitations (status, state);

-- Trilha de auditoria (preenchida pelo aspecto @Audit)
create table audit_logs (
    id          bigserial primary key,
    occurred_at timestamptz not null,
    actor_id    uuid,
    actor_role  varchar(20),
    action      varchar(60) not null,
    target_type varchar(40),
    target_id   varchar(64),
    outcome     varchar(10) not null,
    error_code  varchar(120),
    duration_ms bigint      not null
);
create index ix_audit_logs_occurred on audit_logs (occurred_at desc);
create index ix_audit_logs_target on audit_logs (target_type, target_id);
