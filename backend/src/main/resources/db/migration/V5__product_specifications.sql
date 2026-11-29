-- =====================================================================
-- Specyfikacja modeli i tabele rozmiarów marki (D27).
-- Skład i symbole konserwacji są strukturalne (kody; nazwy w językach interfejsu
-- podaje frontend), wymiary w cm z dokładnością do 0,1.
-- =====================================================================

-- Skład: tekst w tłumaczeniach zastąpiony listą włókien z udziałem procentowym.
-- Dane deweloperskie (produkcji jeszcze nie ma) — skład uzupełnia się ponownie w panelu.
alter table product_translation drop column material_composition;

create table product_composition (
    product_id  uuid        not null references product (id) on delete cascade,
    part        varchar(16) not null,
    position    smallint    not null,
    fiber       varchar(32) not null,
    percent     smallint    not null,
    primary key (product_id, part, fiber),
    constraint ck_product_composition_part check (part in ('SHELL', 'LINING', 'TRIM')),
    constraint ck_product_composition_percent check (percent between 1 and 100),
    constraint ck_product_composition_position check (position >= 0)
);

-- Symbole konserwacji: po jednym z każdego rodzaju (pole puste = nie podano).
-- care_instructions w tłumaczeniach zostaje jako dodatkowa uwaga o pielęgnacji.
alter table product add column care_washing varchar(32);
alter table product add column care_bleaching varchar(32);
alter table product add column care_drying varchar(32);
alter table product add column care_ironing varchar(32);
alter table product add column care_professional varchar(32);

-- Wymiary gotowego modelu: rozmiar x wymiar -> cm (wspólne dla kolorów modelu).
create table product_measurement (
    product_id   uuid         not null references product (id) on delete cascade,
    size_id      uuid         not null references size (id) on delete cascade,
    measurement  varchar(24)  not null,
    value_cm     numeric(5, 1) not null,
    primary key (product_id, size_id, measurement),
    constraint ck_product_measurement_value check (value_cm > 0 and value_cm <= 500)
);

-- ---------------------------------------------------------------------
-- TABELE ROZMIARÓW MARKI — wymiary ciała dla rozmiaru, jedna na kategorię
-- (produkt pokazuje tabelę swojej kategorii albo najbliższego przodka).
-- ---------------------------------------------------------------------
create table size_chart (
    id           uuid        primary key,
    category_id  uuid        not null references category (id) on delete cascade,
    created_at   timestamptz not null,
    updated_at   timestamptz not null,
    version      bigint      not null default 0,
    constraint uq_size_chart_category unique (category_id)
);

create table size_chart_column (
    size_chart_id  uuid        not null references size_chart (id) on delete cascade,
    position       smallint    not null,
    measurement    varchar(24) not null,
    primary key (size_chart_id, measurement)
);

create table size_chart_value (
    size_chart_id  uuid          not null references size_chart (id) on delete cascade,
    size_id        uuid          not null references size (id) on delete cascade,
    measurement    varchar(24)   not null,
    min_cm         numeric(5, 1) not null,
    max_cm         numeric(5, 1),
    primary key (size_chart_id, size_id, measurement),
    constraint ck_size_chart_value_range check (min_cm > 0 and (max_cm is null or max_cm > min_cm))
);
