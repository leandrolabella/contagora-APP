-- Verificação em duas etapas por e-mail, recuperação de senha e comprovante de compra.

alter table users add column two_factor_enabled boolean not null default false;

-- Códigos de uso único enviados por e-mail. Só o hash SHA-256 fica no banco.
--   PASSWORD_RESET  token longo do link "esqueci minha senha" (30 min)
--   LOGIN           código de 6 dígitos pedido no login quando a verificação em duas etapas está ativa (10 min)
--   ENABLE_2FA      código de 6 dígitos que confirma o e-mail antes de ativar a verificação (10 min)
create table one_time_code (
    id         bigint generated always as identity primary key,
    user_id    bigint      not null references users (id) on delete cascade,
    purpose    varchar(20) not null check (purpose in ('PASSWORD_RESET', 'LOGIN', 'ENABLE_2FA')),
    code_hash  varchar(64) not null,
    expires_at timestamptz not null,
    attempts   integer     not null default 0,
    used_at    timestamptz,
    created_at timestamptz not null default now()
);
create index ix_one_time_code_user_purpose on one_time_code (user_id, purpose);
create unique index uk_one_time_code_reset_hash on one_time_code (code_hash) where purpose = 'PASSWORD_RESET';

-- Comprovante (foto ou PDF) de uma compra. No máximo um por compra; some junto com ela.
create table purchase_receipt (
    purchase_id  bigint       primary key references purchase (id) on delete cascade,
    file_name    varchar(255) not null,
    content_type varchar(100) not null,
    size_bytes   integer      not null check (size_bytes > 0),
    data         bytea        not null,
    created_at   timestamptz  not null default now()
);
