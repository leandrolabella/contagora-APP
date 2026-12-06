-- Domínio central do Contagora.
--   users        dono da conta (login entra numa migration futura)
--   person       pessoas a quem o dono empresta os cartões; o próprio dono é uma person com owner = true
--   card         cartões do dono, com dia de fechamento e de vencimento da fatura
--   purchase     compra feita num cartão por uma pessoa
--   installment  parcelas da compra, cada uma já atribuída à fatura (mês de vencimento) em que cai

create table users (
    id         bigint generated always as identity primary key,
    name       varchar(100) not null,
    email      varchar(254) not null,
    created_at timestamptz  not null default now(),
    constraint uk_users_email unique (email)
);

create table person (
    id         bigint generated always as identity primary key,
    user_id    bigint       not null references users (id) on delete cascade,
    name       varchar(100) not null,
    owner      boolean      not null default false,
    created_at timestamptz  not null default now()
);
create unique index uk_person_user_name on person (user_id, lower(name));
create unique index uk_person_one_owner on person (user_id) where owner;

create table card (
    id          bigint generated always as identity primary key,
    user_id     bigint      not null references users (id) on delete cascade,
    nickname    varchar(60) not null,
    brand       varchar(30) not null
        check (brand in ('MASTERCARD', 'VISA', 'ELO', 'AMERICAN_EXPRESS', 'HIPERCARD', 'DISCOVER', 'OTHER')),
    closing_day integer     not null check (closing_day between 1 and 31),
    due_day     integer     not null check (due_day between 1 and 31),
    created_at  timestamptz not null default now()
);
create unique index uk_card_user_nickname on card (user_id, lower(nickname));

create table purchase (
    id                bigint generated always as identity primary key,
    card_id           bigint        not null references card (id),
    person_id         bigint        not null references person (id),
    description       varchar(200)  not null,
    total_amount      numeric(12, 2) not null check (total_amount > 0),
    installment_count integer       not null check (installment_count between 1 and 72),
    purchase_date     date          not null,
    created_at        timestamptz   not null default now()
);
create index ix_purchase_card on purchase (card_id);
create index ix_purchase_person on purchase (person_id);

create table installment (
    id              bigint generated always as identity primary key,
    purchase_id     bigint         not null references purchase (id) on delete cascade,
    number          integer        not null check (number >= 1),
    amount          numeric(12, 2) not null check (amount > 0),
    -- mês da fatura (mês de vencimento), sempre no dia 1
    statement_month date           not null check (extract(day from statement_month) = 1),
    constraint uk_installment_purchase_number unique (purchase_id, number)
);
create index ix_installment_statement_month on installment (statement_month);
