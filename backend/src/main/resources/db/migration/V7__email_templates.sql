-- =====================================================================
-- Edytowalne treści e-maili transakcyjnych kont kupców (D34).
-- Wiersz na każdy rodzaj e-maila; język bez wiersza
-- w email_template_text używa wzoru z kodu aplikacji. Bez historii wersji — kolumna
-- version służy optymistycznemu blokowaniu edycji w panelu.
-- Treść to pola strukturalne (zwykły tekst, escapowany przy renderowaniu), nie HTML.
-- =====================================================================

create table email_template (
    kind        varchar(32)  primary key,
    updated_at  timestamptz,
    updated_by  uuid references admin_user (id) on delete set null,
    version     bigint       not null default 0,
    constraint ck_email_template_kind check (kind in ('VERIFY_EMAIL', 'ACCOUNT_EXISTS', 'ACCOUNT_APPROVED',
        'ACCOUNT_REJECTED', 'PASSWORD_RESET', 'ACCOUNT_DELETED', 'STAFF_PENDING_BUYER'))
);

create table email_template_text (
    kind          varchar(32)    not null references email_template (kind) on delete cascade,
    language      varchar(2)     not null,
    subject       varchar(150)   not null,
    heading       varchar(150)   not null,
    body          varchar(3000)  not null,
    button_label  varchar(60)    not null,
    footnote      varchar(1500),
    primary key (kind, language),
    constraint ck_email_template_text_language check (language in ('pl', 'en', 'cs', 'uk')),
    -- powiadomienie zespołu marki wychodzi tylko po polsku (panel jest po polsku)
    constraint ck_email_template_text_staff check (kind <> 'STAFF_PENDING_BUYER' or language = 'pl')
);

-- Wiersz każdego rodzaju istnieje od początku (bez treści = same wzory). Dzięki temu pierwszy zapis
-- w panelu już podnosi wersję i dwie równoległe edycje „od wzoru” nie nadpiszą się po cichu.
insert into email_template (kind) values
    ('VERIFY_EMAIL'), ('ACCOUNT_EXISTS'), ('ACCOUNT_APPROVED'), ('ACCOUNT_REJECTED'),
    ('PASSWORD_RESET'), ('ACCOUNT_DELETED'), ('STAFF_PENDING_BUYER');
