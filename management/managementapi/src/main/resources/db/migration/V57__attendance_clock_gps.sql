-- Picagem por localização, fase 1 (2026-12-03): cada obra diz que métodos de
-- picagem aceita, e a picagem ganha lugar para a evidência GPS. Desenho e o
-- porquê de cada decisão em notes/roadmap/picagem-por-localizacao.md.
set search_path to attendance, worksite, public;

-- O método novo. Não é usado nesta migração: um valor novo de enum só fica
-- disponível depois do commit da transação que o cria (como na V49).
alter type attendance.time_entry_source add value if not exists 'GPS';

-- Como cada obra aceita picagens. Sem linha = QR ligado, GPS desligado, que é o
-- comportamento até aqui: as obras existentes não precisam de backfill.
-- Tabela própria e não colunas no enterprise_clock_code, cujo `code` é NOT NULL
-- (uma obra só com GPS não teria código).
create table if not exists attendance.enterprise_clock_settings (
    id            uuid        not null default gen_random_uuid() primary key,
    created_at    timestamptz not null default now(),
    updated_at    timestamptz not null default now(),
    enterprise_id uuid        not null references worksite.enterprises(id) on delete cascade,
    qr_enabled    boolean     not null default true,
    gps_enabled   boolean     not null default false,
    gps_radius_m  integer     not null default 100,
    constraint uq_enterprise_clock_settings_enterprise unique (enterprise_id),
    -- Os dois desligados faria a obra recusar toda a gente em silêncio; para parar
    -- as picagens há o estado da obra.
    constraint ck_enterprise_clock_settings_some_method check (qr_enabled or gps_enabled),
    -- Abaixo de 25 m o próprio erro do GPS chumba quem lá está; acima de 1 km já
    -- não diz "estava na obra".
    constraint ck_enterprise_clock_settings_radius check (gps_radius_m between 25 and 1000)
);

create trigger tg_upd__enterprise_clock_settings
    before update on attendance.enterprise_clock_settings
    for each row execute function worksite.tg_set_updated_at();

-- A evidência de uma picagem por localização: onde estava o telemóvel no instante
-- em que picou. Imutável (não entra na time_entry_revision). Todas ou nenhuma;
-- "source = GPS ⇔ preenchidas" garante-o o TimeEntryService, porque o check não
-- pode referir 'GPS' na mesma transação que o cria.
alter table attendance.time_entry
    add column if not exists gps_latitude   numeric(9,6),
    add column if not exists gps_longitude  numeric(9,6),
    add column if not exists gps_accuracy_m integer,
    add column if not exists gps_distance_m integer;

alter table attendance.time_entry
    add constraint ck_time_entry_gps_all_or_none check (
        (gps_latitude is null and gps_longitude is null and gps_accuracy_m is null and gps_distance_m is null)
        or (gps_latitude is not null and gps_longitude is not null and gps_accuracy_m is not null and gps_distance_m is not null)
    );
