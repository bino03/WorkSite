# Faturas de obra — modelo alvo

> **Estado: implementado — fases 1 a 6 (2026-09-04 → 2026-09-18), as 3 obras reais migradas.** Este
> ficheiro é o **registo das decisões** de desenho, não a descrição do que existe: para o estado atual
> ver [[database.md]] e [[api.md]]. Fica só por fazer a fase 7 (conciliação bancária), que espera
> pelo formato real dos extratos. As secções abaixo mantêm o tempo verbal original ("vai ter").
> O mapa coluna-a-coluna com o Excel está em [[excel-parity.md]]. O faseamento e os critérios de
> aceitação estão em `notes/roadmap/plans/2026-09-04-alinhamento-excel-app.md`.
>
> Desenhado em 2026-09-04 com o utilizador. As decisões marcadas **[decidido]** foram tomadas por ele;
> as marcadas **[proposto]** são a recomendação do Claude, aceites por omissão até serem contrariadas.

## 1. A mudança de fundo: a fatura é o registo, não o ficheiro

Hoje `construction_invoice` **é** o ficheiro: `bucket`/`storage_key` são `NOT NULL`. No Excel a
unidade é a **linha de despesa**, que pode ter zero documentos ("Imprimir fatura", "Pedir fatura",
27 linhas do Vila Petrus lançadas à mão) ou vários (a foto do WhatsApp e depois o PDF do Bizdocs;
a página 1 e a página 2 digitalizadas em dias diferentes).

**[decidido]** Uma fatura tem **0..N documentos**. O ficheiro sai de `construction_invoice` para
uma tabela própria.

```
construction_invoice            (o registo: nº, data, fornecedor, valor, âmbito, estado)
 ├── construction_invoice_document  0..N  (cada ficheiro: foto, PDF, página)
 ├── construction_expense           0..N  (afetação a rubricas — pode repartir)
 ├── invoice_payment                0..N  → payment (pagamentos, agregáveis)
 └── construction_invoice (related_invoice_id)  0..N  notas de crédito desta fatura
```

## 2. Tabelas

Convenções de sempre: PK `uuid`, `created_at`/`updated_at` com o trigger `tg_set_updated_at`,
`created_by → profile`. Só se listam as colunas que mudam ou nascem.

### 2.1 `construction_invoice` — alterações

| Coluna | Mudança | Porquê |
|---|---|---|
| `bucket`, `storage_key`, `original_filename`, `mime_type`, `size_bytes`, `original_size_bytes`, `thumbnail_key`, `thumbnail_mime`, `checksum_sha256` | **saem** para `construction_invoice_document` | 0..N documentos |
| `enterprise_id` | passa a **nullable** | quarentena e despesas da empresa |
| `scope` | **nova**, enum `invoice_scope`: `PROJECT` / `COMPANY` / `UNIDENTIFIED` | `PROJECT` exige `enterprise_id`; os outros dois exigem `enterprise_id IS NULL` (check constraint). Ver §3 |
| `document_type` | **nova**, enum `invoice_document_type`: `INVOICE` / `CREDIT_NOTE` | o QR da AT traz o tipo no campo `D` (`FT`, `FR`, `FS`, `NC`, `RC`…): `NC` → `CREDIT_NOTE`; `RC`/`RG` (recibos) **não** são faturas, são prova de pagamento (§5) |
| `related_invoice_id` | **nova**, FK auto-referenciada, `ON DELETE RESTRICT` | obrigatória quando `document_type = CREDIT_NOTE`, proibida quando `INVOICE` (check constraint). Ver §6 |
| `document_status` | **nova**, enum `invoice_document_status`: `ARCHIVED` / `MISSING` / `TO_PRINT` / `TO_REQUEST` | traduz as observações "Imprimir fatura" / "Pedir fatura" / linha sem nº. Derivável em parte (tem documento → `ARCHIVED`), mas `TO_PRINT` e `TO_REQUEST` são intenção, não estado — por isso é coluna |
| `description` | **nova** (texto) | o "Produto/Serviço" do Excel. Hoje esse texto vai parar a `construction_expense.name`, o que obriga a ter despesa para ter descrição |
| `possible_enterprises`, `ask_whom` | **novas** (texto, nullable) | só fazem sentido em `UNIDENTIFIED` — as colunas `Obras possíveis` e `Perguntar a` da quarentena. `Aqui desde` = `created_at` |
| `total_amount` | mantém-se `numeric(14,2)`, **sempre positivo** | o sinal vem do `document_type`, nunca do valor (§6) |

Índices de unicidade (ver [[excel-parity.md]] §5 — decisão 18 do Vilatro): passam de por-projeto a
**globais**: `uq_invoice_atcud (invoice_atcud)`, `uq_invoice_nif_number (supplier_nif, invoice_number)`,
ambos parciais (`where … is not null`). O checksum vai com o ficheiro para a tabela de documentos, também
global.

### 2.2 `construction_invoice_document` — nova

| Coluna | Notas |
|---|---|
| `invoice_id` | FK → `construction_invoice`, `ON DELETE CASCADE` |
| `bucket`, `storage_key`, `original_filename`, `mime_type`, `size_bytes`, `original_size_bytes`, `thumbnail_key`, `thumbnail_mime` | tal como estão hoje na fatura |
| `checksum_sha256` | único **global** (parcial) — o mesmo ficheiro não entra duas vezes em lado nenhum |
| `kind` | enum `invoice_document_kind`: `ORIGINAL` / `PAGE` / `PHOTO` / `OTHER` — só para a UI ordenar; nada decide com base nisto |
| `page_number` | nullable; para PDFs partidos página a página |
| `uploaded_by`, `uploaded_at` | saem da fatura para aqui — cada ficheiro tem o seu |
| `qr_payload` | nullable; o texto bruto do QR lido **deste** ficheiro, para auditoria. Os campos interpretados continuam na fatura |

Regra de serviço: ao adicionar um documento a uma fatura que já tem os campos do QR preenchidos, o QR
novo **só avisa** se divergir (nº, NIF, total), não sobrescreve. Ao adicionar a uma fatura vazia
(registada à mão), o QR **preenche** os campos vazios.

### 2.3 `payment` e `invoice_payment` — novas

**[decidido]** "Dar como pago" e "método de pagamento" são uma só operação, e regista-se quem a fez.
**[decidido]** Um pagamento pode liquidar várias faturas (raro, mas acontece: o fornecedor recebe N
faturas numa transferência só — decisão 23 do Vilatro).

**[proposto]** O pagamento é uma entidade própria, e a fatura liga-se a ele por uma tabela de junção.
É a única forma de o caso raro (N faturas, 1 pagamento) e o caso normal (1 fatura, 1 pagamento) serem
**o mesmo modelo** — o caso normal é só um pagamento com uma ligação. Guardar `paid_at`/`paid_by`
diretamente na fatura obrigaria a repetir a mesma informação em N linhas e a manter as N iguais.

`payment`:

| Coluna | Notas |
|---|---|
| `paid_on` | `date` — a data em que o dinheiro saiu (do extrato, do recibo, ou a que o utilizador disser) |
| `method` | enum `payment_method`: `NUMERARIO` / `MULTIBANCO` / `TRANSFERENCIA` / `OUTRO`. Mapa dos valores do Excel em [[excel-parity.md]] §4 |
| `amount` | `numeric(14,2)` — o valor do movimento. No caso normal é igual ao líquido da fatura; no agregado é a soma |
| `reference` | texto, nullable — nº do movimento, "extrato ABANCA 28-08-2026", nome de quem pagou por conta da empresa ("Tabuada Pioneira") |
| `notes` | texto |
| `proof_bucket`, `proof_key`, `proof_filename`, `proof_mime` | nullable — o recibo ou a página do extrato. **Um** ficheiro chega; a conciliação bancária completa (fase 7) traz a tabela de extratos |
| `registered_by`, `registered_at` | quem marcou como pago e quando — é isto que o utilizador pediu. `registered_by` FK → `profile`, `ON DELETE SET NULL` |

`invoice_payment` (junção):

| Coluna | Notas |
|---|---|
| `payment_id`, `invoice_id` | PK composta; `ON DELETE CASCADE` dos dois lados |
| `amount` | `numeric(14,2)` — quanto **deste** pagamento cobre **esta** fatura. No caso normal = `payment.amount` |

Invariantes (serviço, não constraint): `sum(invoice_payment.amount) = payment.amount`; por fatura,
`sum(invoice_payment.amount) ≤ líquido(fatura)` onde líquido = `total_amount − Σ notas de crédito`.

**Estado de pagamento da fatura é derivado, não coluna**: `UNPAID` (sem ligações), `PARTIAL`
(soma < líquido), `PAID` (soma = líquido). É o que a UI mostra e o que a exportação para o Excel escreve
na coluna `Liquidada`. Uma coluna `paid` a duplicar isto divergiria à primeira edição de um pagamento.

Fluxos na UI:

1. **Marcar como paga** (uma fatura): drawer com data, método, referência, prova opcional. Cria um
   `payment` de `amount = líquido` e uma ligação. Um clique, como no Excel.
2. **Registar pagamento agregado**: seleção múltipla de faturas por liquidar do **mesmo fornecedor**
   (aviso, não bloqueio, se forem de fornecedores diferentes), a app mostra a soma e o utilizador confirma
   o valor do movimento. Se o valor não bater com a soma, a app diz quais ficam de fora ou pede a
   repartição — nunca decide sozinha (decisão 23). O drawer tem os mesmos campos do fluxo 1 (data,
   método, referência, prova, **notas**).
   **"Pagas juntas" não se escreve à mão** [decidido 2026-09-04]: é um facto estrutural — um `payment`
   com N ligações — e a UI gera-o em cada fatura ("pago em 28-08-2026 por transferência, junto com
   FT A e FT B"). Escrevê-lo em texto seria uma segunda cópia que fica errada ao tirar uma fatura do
   pagamento. `payment.notes` é para o que a app **não** deduz: "pago pela Tabuada Pioneira", "desconto
   de 2% por pronto pagamento", "inclui a caução". `payment.reference` é para a prova.
3. **Anular**: apagar o pagamento repõe as faturas a `UNPAID`. Fica em `activity_log`. **Exceção** (2026-12-09): um pagamento criado pela **folha de caixa** do gestor de obra (associar uma fatura a uma despesa da folha paga-a em numerário, `reference` `Folha de caixa PG 2026/03`, `notes` `Pago por <nome>`) não se anula aqui — `CASH_011`; desassocia-se na folha, que apaga o pagamento. No detalhe da fatura vem com `fromCashSheet = true`. Apagar a fatura apaga esse pagamento e deixa a despesa da folha sem fatura. Ver [[api]] → "Folhas de caixa".

Notas de crédito **não** se pagam: liquidam a fatura a que pertencem (baixam o líquido).

### 2.4 `construction_expense` — alterações

| Coluna | Mudança | Porquê |
|---|---|---|
| índice `uq_expense_invoice` | **cai** | uma fatura reparte-se por várias rubricas (já acontece no Excel: `FRA4 2026V2/1608` em duas linhas). A `V16` previa isto |
| `total_price` | pode ser **negativo** só quando a fatura é `CREDIT_NOTE` (check via serviço) | §6 |
| `name` | passa a nullable; por omissão herda `invoice.description` | a descrição vive na fatura |

Invariante: por fatura, `Σ expense.total_price = ±total_amount` (positivo em `INVOICE`, negativo em
`CREDIT_NOTE`). Uma fatura com despesas cuja soma não bate fica assinalada "repartição incompleta" —
aviso, não bloqueio, para o utilizador poder repartir em dois momentos.

### 2.5 `enterprises` — alterações

| Coluna | Notas |
|---|---|
| `slug` | **nova**, `text`, único parcial. É o **nome da pasta no vault Vilatro** (`Vila Petrus`, `Vila Aleu`, `Villa Atrium`). Chave da migração nos dois sentidos — ver [[excel-parity.md]] §2 |
| `is_test` | **nova**, boolean, default `false`. "Vila Sol" é só de teste **[decidido]**; nunca entra numa exportação nem numa soma da empresa |

### 2.6 `invoice_incident` — nova (fase 5) ✅

> **Implementada na fase 5 (`V33`, 2026-09-09).** Colunas finais: `title`, `body` (markdown),
> `resolved_at`, `resolved_by`, `created_by`, mais a junção `invoice_incident_invoice`. Sem
> `occurred_on` — o `created_at` da `BaseEntity` chega. Sem soft-delete. CRUD em
> `/invoice-incidents` (`InvoiceIncidentController`, tudo `ADMIN`); ver [[api.md]] → "Inconsistências".
> A criação é **sempre manual**: a transferência devolve `suggestIncident` mas não cria nada.

O `Registo de inconsistências` do Vilatro: uma nota por ocorrência, escrita para se mostrar a quem está
na obra. Sem isto, as transferências e correções ficam só no `activity_log`, que não é legível por quem
não é da app.

### 2.7 `supplier_rubric_rule` — **adiada** (não entrou na fase 4)

> ⚠️ **Decidido a 2026-09-08: esta tabela não foi criada.** A fase 4 fez-se só com histórico.

O desenho era: "as faturas do fornecedor X nesta obra vão sempre para a rubrica Y", com
`enterprise_id` (nullable — regra global se nulo), `supplier_nif`, `budget_item_id`, `created_by`.

**Porque ficou de fora.** O que uma regra dá além do histórico é uma linha só — "declarar antes de
existir qualquer fatura". Os outros três casos já estão cobertos pelos níveis 3-4 da cascata do §7:
a 2ª fatura na obra, a 1ª fatura numa obra nova (pelo `code`), e corrigir uma classificação má —
esta última corrige-se sozinha porque a query é "a rubrica **mais usada**", não "a última". Contra
isso, uma regra envelhece: reimportar um orçamento dá ids novos, e num fornecedor que vende de tudo
(um Leroy Merlin) uma regra fixa está *ativamente errada*, porque a rubrica certa muda de fatura
para fatura. O que decidiu: **no vault da Vilatro nunca houve tabela de regras** — este passo era o
`associar-rubricas` com o Claude a ler histórico —, portanto cortá-la não parte a paridade.

Reversível: acrescentar a tabela mais tarde só põe dois degraus por cima da cascata, sem invalidar
nada do que foi feito. Ver §7 e `notes/roadmap/plans/2026-09-08-fase4-rubricas.md`.

## 3. Âmbito da fatura: obra, empresa, ou ainda não se sabe

**[decidido]** A app precisa de um sítio para faturas cuja obra não se sabe, e de mudar faturas de obra.

| `scope` | `enterprise_id` | Equivalente no Vilatro | O que a UI mostra |
|---|---|---|---|
| `PROJECT` | obrigatório | `Empreendimentos\<Obra>\` | dentro do projeto, como hoje |
| `COMPANY` | nulo | `Despesas da empresa\` | página "Despesas da empresa" (menu principal). Não entra em nenhuma soma de obra. Combustível de viatura, AdBlue, comissões bancárias, impostos — decisão 21 |
| `UNIDENTIFIED` | nulo | `Faturas por identificar\` | página "Por identificar" (menu principal), com `possible_enterprises`, `ask_whom` e "aqui desde" (`created_at`), ordenada da mais antiga para a mais recente |

Regras (decisões 16 e 24 do Vilatro, que a app **honra**):

- Uma fatura em `UNIDENTIFIED` **não pode ter despesas** — a rubrica é da obra, e não há obra.
- Pode ter pagamentos — uma fatura em quarentena pode já estar paga.
- Sair da quarentena é uma **transferência** (§4), nunca uma edição direta de `enterprise_id`.
- Regras de identificação automática ("data anterior a 15-05-2026 → Villa Atrium") **não** entram na
  app: são regras de um momento e de uma obra, decididas pelo utilizador; ficam no Vilatro.

## 4. Transferir uma fatura de obra ✅ (fase 5, 2026-09-09)

**[implementado]** Operação própria: `POST /construction-invoices/{id}/transfer` com
`{ targetScope, targetEnterpriseId?, reason }` (a rota ficou no `ConstructionInvoiceController`, junto
das outras de fatura, não numa aninhada em `/enterprises`). Cobre os três fluxos do Vilatro: obra → obra
(Fluxo A), quarentena → obra (Fluxo B), obra → empresa/quarentena. Ver [[api.md]] → "Transferir faturas".

O que a operação faz, nesta ordem, numa transação:

1. Valida: `reason` obrigatório (`@NotBlank`); destino ≠ origem (`INVOICE_032`); se destino é `PROJECT`,
   a obra existe e não é `is_test` (`INVOICE_031`). Chamar sobre uma NC → `INVOICE_033`.
2. Guarda a repartição antiga — a da fatura **e a de cada NC ligada** — no `activity_log`
   (`activity_type = transfer`, snapshot em `metadata` JSONB), **de forma síncrona**. Só depois apaga
   as `construction_expense` da fatura e das NC (as rubricas eram da obra antiga).
3. Atualiza `scope` + `enterprise_id` na fatura **e nas NC ligadas** (seguem a fatura). Para
   `COMPANY`/`UNIDENTIFIED` a obra é limpa (check `ck_invoice_scope_enterprise`). Documentos e
   pagamentos **ficam** — presos pela FK `invoice_id`. Um pagamento agregado que passe a atravessar
   obras é aceite (o invariante "mesma obra" só valia à criação).
4. Devolve `{ invoice, suggestIncident }`. `suggestIncident` fica `true` quando havia repartição,
   pagamentos ou NC — a UI oferece então criar um `invoice_incident` (§2.6), mas **não o cria sozinha**.

O detalhe da fatura ganhou `transfers[]` (projeção das entradas `transfer` do `activity_log`, só no
detalhe). **Nunca** se "apaga e relança": perde-se o documento, a ordem de segurança, e o porquê.

## 5. Recibos

Um recibo (`RC`/`RG` no QR) **não é uma fatura**: não gera despesa nem entra em soma nenhuma. É prova de
pagamento. Se chegar um recibo sem a fatura estar na app, a app pede para registar a fatura primeiro
(pode ser sem documento, §1).

**[decidido 2026-11-27]** O recibo passa a ser um **documento próprio**, `supplier_receipt`, ligado a N
faturas pela junção `invoice_receipt` (com o valor por fatura). Deixa de ser `payment.proof_*`. Até agora
ia para a prova, mas a prova só leva um ficheiro e só vale para um pagamento, o que falha em três casos
reais do import do email: o recibo chega depois de as faturas terem sido pagas uma a uma (N
pagamentos, um recibo), o pagamento já tem o extrato como prova, e o recibo tem identidade própria
(nº, data, NIF do emissor) que serve para detetar duplicados.

- **O recibo não entra no estado de pagamento.** O estado continua derivado só de `invoice_payment`
  (§2.3). Isto evita duas fontes para "está paga?", e a coluna `Liquidada` do Excel não muda.
- Um recibo é de **um só fornecedor** (bloqueia), mas pode atravessar obras.
- Valor ≠ soma das faturas: **avisa, não bloqueia**.
- Ao adicionar o recibo a faturas por liquidar, a UI **oferece** registar o pagamento agregado. Nunca o
  cria sozinha.
- `payment.proof_*` fica para o extrato e o comprovativo de transferência. Os recibos antigos que lá
  estão não se migram.
- Fica de fora da exportação para a pasta do Vilatro, como as provas (o Excel não arquiva recibos).

Desenho, rotas e fases: `notes/roadmap/recibos.md`.

## 6. Notas de crédito

**[decidido]** A app tem notas de crédito. **[decidido, com a opinião do Claude pedida]** Só existem
associadas a uma fatura já lançada.

**Opinião**: concordo, e por três razões que ajudam a fechar o desenho:

1. Uma nota de crédito sozinha não reduz nada — o seu único significado é "esta fatura vale menos X".
   Sem a fatura, o valor entrava no orçamento como um negativo órfão e falseava a rubrica.
2. Obrigar à ligação é o que torna o líquido calculável: `líquido = total − Σ NC`. É esse líquido que
   os pagamentos cobrem (§2.3) e que a comparação orçamento vs. gasto usa.
3. O caso "a fatura original é anterior à app" resolve-se com o §1: regista-se a fatura original
   **sem documento** (`document_status = MISSING`, com a nota "anterior à app"), e a NC liga-se a ela. Não é
   preciso uma exceção no modelo.

Desenho **[proposto]**:

- Mesma tabela (`construction_invoice`, `document_type = CREDIT_NOTE`, `related_invoice_id` obrigatória).
  Partilha tudo o resto: NIF, nº, ATCUD, QR, documentos, duplicados. Uma tabela à parte duplicava tudo isso.
- `total_amount` **positivo** (o valor da NC); o sinal vem do tipo. Evita valores negativos a
  espalharem-se por filtros e somas.
- Mesmo NIF da fatura de origem (validação; aviso se divergir, porque há grupos que faturam com NIFs diferentes).
- **Afetação a rubricas**: a NC gera as suas próprias `construction_expense` com `total_price`
  **negativo**, propostas automaticamente **na mesma proporção** da repartição da fatura de origem, e
  confirmadas pelo utilizador (pode alterar — uma NC pode devolver só um artigo, de uma rubrica só).
  Assim "gasto por rubrica" continua a ser um `SUM` simples, sem casos especiais.
- Uma NC maior do que o líquido restante da fatura é aviso, não erro (acontece com correções em cadeia).
- **Sem NC de NC**: `related_invoice_id` tem de apontar para um `INVOICE`.
- Casos do Excel que isto resolve: Civica (1 537,50 € lançados e devolvidos — hoje são duas linhas que se
  anulam), caução do Manitou (1 000 € reembolsados na entrega).

> **Estado a 2026-09-07** (fase 3 feita — **sem migração**, a `V28` já tinha a coluna e o
> check): `createCreditNote` (`POST /construction-invoices/{origem}/credit-notes`, `ADMIN`) +
> `split-preview`; a NC herda `scope`/obra/NIF da origem, `total_amount` positivo, sem NC de NC
> (`INVOICE_026`), não se paga (`INVOICE_027`). O líquido (`total − Σ NC`) sai em todos os DTOs
> de fatura (`netAmount`/`creditNoteTotal`/`creditNotes[]`), e é o que os pagamentos cobrem e o
> filtro "por liquidar" usa. **Ainda 1→1**: a NC gera **≤1** despesa negativa (a origem só tem
> uma rubrica hoje, por `uq_expense_invoice`); a proposta é calculada proporcionalmente e o
> caso "−70/−30" fica coberto quando a fase 4 largar esse índice. Verificação no browser:
> [[verificacao-browser-pendente]] §1d.

## 7. Associar a rubricas — "o mais completa e eficaz possível"

**[decidido]** É prioridade. O que "eficaz" quer dizer aqui, e como se consegue:

**Um ecrã de classificação em lote**, não fatura a fatura: a lista das faturas por associar de uma obra,
com o documento visível ao lado, e a rubrica escolhida sem sair da lista. É o `associar-rubricas` do
Vilatro, mas com o Claude substituído pela app.

**Sugestão com origem declarada**, por esta ordem, e a primeira que existir vem pré-selecionada:

1. ~~`supplier_rubric_rule` desta obra para este NIF~~ — **adiada**, ver §2.7;
2. ~~regra global para este NIF~~ — **adiada**;
3. `HISTORY_PROJECT` — a rubrica onde as faturas deste NIF **costumam** ser lançadas nesta obra
   (índice `idx_invoice_supplier_nif` já existe para isto). Implementado como "a mais usada", não
   "a última": assim uma classificação errada isolada não passa a mandar na sugestão;
4. `HISTORY_GLOBAL` — a rubrica onde este NIF foi lançado **noutra obra**, traduzida por `code`
   para a árvore desta (o código `4.2.1` é o mesmo em orçamentos do mesmo empreiteiro). Se esta
   obra não tiver esse código, não há sugestão — que é a resposta à pergunta em aberto sobre
   empreiteiros diferentes;
5. nada — o utilizador procura.

A UI diz **porquê** sugere ("4 das 5 faturas da Casa Dolores nesta obra foram para 5.1.2") — a frase
vem pronta do backend em `explanation`. Sugestão nunca grava sozinha (decisão 8): o utilizador
confirma. ~~A confirmação oferece "criar regra para este fornecedor nesta obra?"~~ — sem regras, não
há oferta nenhuma; o histórico aprende sozinho da confirmação.

**Procurar na árvore**: um só campo que aceita código (`4.2`) ou texto (`betão`), mostra o caminho
completo (`4. Estrutura › 4.2 Lajes › 4.2.1 …`) e o orçamentado vs. gasto de cada resultado. Rubricas
`HEADING` e `NOTE` não são selecionáveis; qualquer `ITEM` é, **a qualquer profundidade** — o capítulo
`4` é um `ITEM` com `code = "4"` e aceita despesas. Classificar ao capítulo (como o Vilatro faz hoje)
e refinar depois é legítimo; a app assinala "classificada ao capítulo" para se poder filtrar.

**Repartir**: "dividir por rubricas" abre N linhas com valores que têm de somar ao total; a app
propõe o resto automaticamente na última linha.

**Atalhos**: "igual à anterior", e classificar várias faturas selecionadas para a mesma rubrica de uma vez.

**Fatura sem valor ou sem data** (`MISSING`): pode ser classificada, mas a despesa nasce com
`total_price = 0` e fica assinalada — a comparação orçamento vs. gasto avisa quantas dessas existem.

## 8. O que se mantém como está

- Duas datas: `invoice_date` (documento) e `uploaded_at` (agora no documento) / `created_at` (registo).
- `sent_to_accountant{,_by,_at}` na fatura — é o `Bizdocs` do Excel.
- `supplier` global por NIF.
- Árvore de rubricas e importador do "Orçamento inicial".
- Ficheiros só como `bucket` + `storage_key`, nunca URL.

## 9. Impacto no `worksite-expenses` (Next.js só-leitura)

> **Já não se aplica.** O `worksite-expenses` foi descartado a 2026-09-06 e o role `worksite_expenses_ro`
> com que lia a base de dados foi revogado e apagado na `V37` (2026-09-19). Só o backend liga à base de
> dados — ver [[security]] → "Modelo de confiança na base de dados". Fica o título para as referências
> antigas não partirem.

## Relacionado

- [[excel-parity.md]] — o contrato coluna-a-coluna com o Excel, e a migração nos dois sentidos.
- [[database.md]] — o schema que existe hoje.
- [[api.md]] — os endpoints que existem hoje.
- `notes/roadmap/plans/2026-09-04-alinhamento-excel-app.md` — as fases e os critérios de aceitação.
