-- =============================================================
-- V59__cash_sheet.sql
-- A folha de caixa do gestor de obra: o dinheiro que lhe é
-- entregue (entradas) e o que ele gasta (despesas), numa folha
-- numerada por gestor e ano ("PG 2026/03") que se fecha e imprime.
--
-- A folha é da PESSOA (o papel diz "Obra: Várias"); a obra vai em
-- cada linha, e uma linha sem obra é despesa da empresa.
-- O saldo é derivado (transporte + entradas − despesas); só ao
-- fechar se grava, e esse valor é o transporte da folha seguinte.
--
-- Uma linha pode, mais tarde, ser associada a UMA fatura: a app
-- cria então um payment NUMERARIO "Pago por <gestor>" (fase 3).
--
-- Sem RLS nem grants, como a V31/V56: só o backend liga à BD.
-- Spec: notes/roadmap/folha-de-caixa.md (Revisão 2026-12-09).
-- =============================================================

set search_path to worksite, public;

create type worksite.cash_sheet_status as enum ('OPEN', 'CLOSED');

create table if not exists worksite.cash_sheet (
    id              uuid          not null default gen_random_uuid() primary key,
    created_at      timestamptz   not null default now(),
    updated_at      timestamptz   not null default now(),
    -- perfil SITE_MANAGER (validado no serviço: o enum não se pode usar aqui, ver V58)
    manager_id      uuid          not null references worksite.profile(id),
    year            int           not null,
    number          int           not null check (number > 0),
    -- "Transporte": o closing_balance da folha anterior (só a primeira se edita)
    opening_balance numeric(14,2) not null default 0,
    status          worksite.cash_sheet_status not null default 'OPEN',
    -- gravado ao fechar; apagado ao reabrir
    closing_balance numeric(14,2),
    closed_at       timestamptz,
    -- "Verificou" no papel
    closed_by       uuid          references worksite.profile(id) on delete set null,
    notes           text,
    constraint uq_cash_sheet_manager_year_number unique (manager_id, year, number)
);

create trigger tg_cash_sheet_updated_at
    before update on worksite.cash_sheet
    for each row execute function worksite.tg_set_updated_at();

-- a caixa física é uma: no máximo uma folha aberta por gestor
create unique index if not exists uq_cash_sheet_one_open
    on worksite.cash_sheet (manager_id) where status = 'OPEN';

-- ── entradas de dinheiro (entrega inicial, reposição de caixa) ──
create table if not exists worksite.cash_sheet_top_up (
    id            uuid          not null default gen_random_uuid() primary key,
    created_at    timestamptz   not null default now(),
    updated_at    timestamptz   not null default now(),
    sheet_id      uuid          not null references worksite.cash_sheet(id) on delete cascade,
    received_on   date          not null,
    method        worksite.payment_method not null,
    amount        numeric(14,2) not null check (amount > 0),
    bank          text,          -- "Banco" do papel
    reference     text,          -- "Número" do papel
    notes         text,
    registered_by uuid          references worksite.profile(id) on delete set null
);

create trigger tg_cash_sheet_top_up_updated_at
    before update on worksite.cash_sheet_top_up
    for each row execute function worksite.tg_set_updated_at();

create index if not exists idx_cash_sheet_top_up_sheet on worksite.cash_sheet_top_up(sheet_id);

-- ── as despesas ────────────────────────────────────────────────
create table if not exists worksite.cash_sheet_line (
    id            uuid          not null default gen_random_uuid() primary key,
    created_at    timestamptz   not null default now(),
    updated_at    timestamptz   not null default now(),
    sheet_id      uuid          not null references worksite.cash_sheet(id) on delete cascade,
    spent_on      date          not null,
    description   text          not null,
    -- null = despesa da empresa (o "Vilatro" do papel)
    enterprise_id uuid          references worksite.enterprises(id),
    -- o lote; os lotes apagam-se por soft-delete, por isso fica o que tinha
    budget_id     uuid          references worksite.construction_budget(id) on delete set null,
    amount        numeric(14,2) not null check (amount > 0),
    -- no máximo uma fatura por linha, e uma fatura numa linha só
    invoice_id    uuid          references worksite.construction_invoice(id) on delete set null,
    -- o pagamento que a associação criou (apagado ao desassociar)
    payment_id    uuid          references worksite.payment(id) on delete set null,
    registered_by uuid          references worksite.profile(id) on delete set null,
    constraint uq_cash_sheet_line_invoice unique (invoice_id),
    constraint ck_cash_sheet_line_budget_needs_enterprise check (budget_id is null or enterprise_id is not null)
);

create trigger tg_cash_sheet_line_updated_at
    before update on worksite.cash_sheet_line
    for each row execute function worksite.tg_set_updated_at();

create index if not exists idx_cash_sheet_line_sheet on worksite.cash_sheet_line(sheet_id);
create index if not exists idx_cash_sheet_line_payment on worksite.cash_sheet_line(payment_id);

-- ── auditoria ────────────────────────────────────────────────
alter type worksite.entity_type add value if not exists 'cash_sheet';
