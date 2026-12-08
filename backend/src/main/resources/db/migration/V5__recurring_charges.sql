-- Cobranças recorrentes: assinaturas (sem prazo, até cancelar) ou mensalidades com prazo (N cobranças).
-- As cobranças de cada mês não são gravadas: saem do mês da primeira fatura, do prazo e do histórico de valores.
create table recurring_charge (
    id           bigint generated always as identity primary key,
    card_id      bigint       not null references card (id),
    description  varchar(200) not null,
    -- data da primeira cobrança; as seguintes caem no mesmo dia dos meses seguintes
    start_date   date         not null,
    -- fatura (mês de vencimento) da primeira cobrança, sempre no dia 1
    first_month  date         not null check (extract(day from first_month) = 1),
    -- quantidade de cobranças; nulo = sem prazo
    charge_count integer      check (charge_count between 1 and 600),
    -- encerrada: última fatura cobrada (dia 1); nulo = segue cobrando
    end_month    date         check (extract(day from end_month) = 1),
    created_at   timestamptz  not null default now(),
    check (end_month is null or end_month >= first_month)
);
create index ix_recurring_charge_card on recurring_charge (card_id);

create table recurring_charge_person (
    recurring_charge_id bigint not null references recurring_charge (id) on delete cascade,
    person_id           bigint not null references person (id),
    primary key (recurring_charge_id, person_id)
);
create index ix_recurring_charge_person_person on recurring_charge_person (person_id);

-- Histórico de valores: cada linha vale a partir da fatura from_month até a próxima mudança.
create table recurring_charge_price (
    id                  bigint generated always as identity primary key,
    recurring_charge_id bigint         not null references recurring_charge (id) on delete cascade,
    from_month          date           not null check (extract(day from from_month) = 1),
    amount              numeric(12, 2) not null check (amount > 0),
    constraint uk_recurring_charge_price_month unique (recurring_charge_id, from_month)
);
