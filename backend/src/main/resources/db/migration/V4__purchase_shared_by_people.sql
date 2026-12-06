-- Uma compra pode ser dividida entre várias pessoas (ex.: mercado da casa).
-- O valor de cada parcela é repartido em partes iguais entre elas na hora de montar o acerto;
-- os centavos que sobram vão para a primeira pessoa (o dono do cartão primeiro, depois por nome).
create table purchase_person (
    purchase_id bigint not null references purchase (id) on delete cascade,
    person_id   bigint not null references person (id),
    primary key (purchase_id, person_id)
);
create index ix_purchase_person_person on purchase_person (person_id);

insert into purchase_person (purchase_id, person_id)
select id, person_id from purchase;

drop index ix_purchase_person;
alter table purchase drop column person_id;
