# 📡 Referência da API

Base URL (dev): `http://localhost:8080`. Produção: `https://worksite-vilatro.fly.dev` — a mesma origem que serve o Backoffice. Sem `context-path` global (`server.port: ${PORT:8080}`) — todas as rotas são relativas à raiz.

Ver [[security.md]] para as regras de acesso (público vs `ADMIN`/`EMPLOYEE`/`ACCOUNTANT`/autenticado) e [[architecture.md]] para quem consome cada grupo de endpoints.

> **Regra base**: `SecurityConfig` termina com `.anyRequest().authenticated()` — tudo o que não estiver explicitamente `permitAll()` exige autenticação. Onde a tabela diz "autenticado", é este default a atuar (o controller não tem `@PreAuthorize` próprio).

> **Role `ACCOUNTANT` (desde a `V47`, 2026-10-30)** — para não a repetir em ~150 linhas, as tabelas
> abaixo leem-se assim:
> - onde diz **`ADMIN` ou `EMPLOYEE`**, o `ACCOUNTANT` também acede — em todo o lado;
> - onde diz só **`ADMIN`** numa secção de **Obras** (Projetos, Relações do projeto, Orçamento,
>   Despesas, Faturas de obra e as suas subsecções, Pagamentos, Notas de crédito, Classificar,
>   Transferir, Importar, Inconsistências, Fornecedores), o `ACCOUNTANT` também acede;
> - onde diz só **`ADMIN`** fora dessas (Administração de contas, escritas em Funcionários, `POST`/`DELETE`
>   de Tarefas, `/settings/**`, todo o `/attendance/**`), é **mesmo só `ADMIN`**.
>
> Quem garante a segunda regra é o `WorksEndpointsRoleGuardTest`: falha se um endpoint de
> `enterprises.controller` aceitar `ADMIN` sem `ACCOUNTANT`. Ver [[security.md]] → "Autorização".

---

## Autenticação (`AuthController`, `/auth`)

| Método | Rota | Acesso |
|---|---|---|
| POST | `/auth/login` | público |
| POST | `/auth/refresh` | público |
| POST | `/auth/logout` | público |
| POST | `/auth/accept-invite` | público — token do email → conta + perfil |
| POST | `/auth/forgot-password` | público — pede o link de recuperação |
| POST | `/auth/reset-password` | público — define a password nova a partir do token |
| GET | `/auth/me` | autenticado |

`POST /auth/accept-invite` fecha o ciclo do `POST /auth/admin/invite`: valida o token contra
`settings.pending_invites`, cria o utilizador no Supabase Auth com a password escolhida, cria o
`worksite.profile` com o **role e telefone que vinham do convite** (não do que o cliente enviar) e
marca o convite como `ACCEPTED`. Devolve `204`, sem sessão — a página manda para o login.

Recusa com `USER_013` (token desconhecido, já usado ou cancelado) e `USER_012` (fora do prazo). O
convite fora do prazo é **marcado** `EXPIRED` ao ser recusado: enquanto ficasse `PENDING`,
continuava a bloquear um convite novo para o mesmo email (`existsByEmailAndStatus`). A mensagem
concreta viaja no campo `message` da resposta — o `AcceptInvitePage` mostra essa, não o mapa
genérico de `errorMessages.ts`.

O utilizador do Supabase é criado antes do perfil e essa chamada não é transacional: se o perfil
falhasse a gravar, ficaria uma conta de auth sem perfil (visível no dashboard do Supabase). A ordem
inversa era pior — um perfil sem conta aparece nas listas do Backoffice como se fosse gente.


### Recuperação de password

Fluxo **próprio**, não o `/auth/v1/recover` do Supabase: assim o email sai pelo SMTP de
`settings.email_providers` — o mesmo do convite — e não pelo do dashboard do Supabase, cujo
template não se controla daqui e cujo SMTP gratuito tem limites de rate apertados.

`POST /auth/forgot-password` resolve o email em `auth.users` (entidade `User`; o email **não** vive
em `worksite.profile`), exige que exista `profile` correspondente, queima os pedidos anteriores
ainda por usar e grava um token novo em `settings.password_reset_tokens` com **1 hora** de prazo.

**Responde `204` exista ou não a conta.** É público e sem autenticação: distinguir os dois casos
transformava-o num verificador de contas. O texto do ecrã já está escrito nesses termos ("se
existir uma conta associada a…"). **Uma falha a enviar o email (sem provedor configurado,
SMTP em baixo) também responde `204`** — fica só no log do servidor; até 2026-09-18 subia como
`400 EMAIL_002` e revelava a conta. Não há limite de tentativas — vale a pena quando isto estiver
exposto fora da rede interna.

`POST /auth/reset-password` valida o token (existe, por usar, dentro do prazo), define a password
via Supabase Admin API (`PUT /auth/v1/admin/users/{id}`), marca `used_at` e escreve
`profile.last_token_reset_at`. Este último passo **derruba as sessões abertas**: o
`AccountLockFilter` recusa qualquer JWT emitido antes desse instante. É o que se espera de uma
recuperação — quem a pediu pode estar a fazê-lo por a conta lhe ter fugido.

Recusa com `USER_013` (token desconhecido ou já usado) e `USER_012` (fora do prazo); a mensagem
concreta viaja no campo `message`. A password mínima são 8 caracteres, igual à do convite.

## Administração de contas (`AdminAuthController`, `/auth/admin`)

Toda a classe está anotada com `@PreAuthorize("hasRole('ADMIN')")`.

| Método | Rota | Acesso |
|---|---|---|
| POST | `/auth/admin/create` | `ADMIN` |
| POST | `/auth/admin/invite` | `ADMIN` |
| GET | `/auth/admin/invites` | `ADMIN` |

## Funcionários (`EmployeesController`, `/employees`)

CRUD sobre `worksite.profile` — não existe entidade `Employee` separada.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/employees` | `ADMIN` ou `ACCOUNTANT` — `q`, `role`, `status`, `page`, `size`; `sortBy` = `createdAt` (omissão) \| `name` \| `email` \| `phoneNumber` \| `role` \| `status` (lista fixa no `EmployeeServiceImpl`, outro valor cai em `createdAt`), `sortDir` = `asc` \| `desc`; nulos ao fundo |
| GET | `/employees/{id}` | `ADMIN` ou `ACCOUNTANT` |
| GET | `/employees/assignable` | `ADMIN` ou `ACCOUNTANT` — candidatos a atribuição (tarefas, ausências, picagens); **sem** gestores de obra |
| POST | `/employees/site-managers` | `ADMIN` — cria um gestor de obra **sem conta**: `{name, phoneNumber?}` → perfil `SITE_MANAGER` com `auth_user_id` nulo; `201` |
| PUT | `/employees/{id}` | `ADMIN` |
| DELETE | `/employees/{id}` | `ADMIN` |
| PATCH | `/employees/{id}/block` | `ADMIN` |
| PATCH | `/employees/{id}/unblock` | `ADMIN` |
| PATCH | `/employees/{id}/role` | `ADMIN` |

Todas as respostas com `EmployeeResponseDTO` trazem `me: boolean` — verdadeiro na linha do
próprio utilizador autenticado. Existe para o frontend não ter de guardar o id da sessão só
para se comparar a cada linha da lista; no Backoffice é o que troca as ações da linha por um
único "Editar perfil".

`DELETE /employees/{id}` recusa o próprio com `USER_036` (`PROFILE_CANNOT_DELETE_SELF`): um
admin a eliminar-se ficava de fora sem ninguém que lhe repusesse a conta. `USER_033`
(`PROFILE_CANNOT_DELETE`) continua a ser o de já eliminado / inexistente.

**Gestor de obra (`SITE_MANAGER`) — a role não entra nem sai por outro caminho** (`USER_037`,
`PROFILE_SITE_MANAGER_ROLE_LOCKED`, em `SiteManagerRoleGuard`): `POST /auth/admin/invite` e `POST
/auth/admin/create` recusam-na (criariam um gestor com conta); `PUT /employees/{id}` e `PATCH
/employees/{id}/role` recusam passar alguém a `SITE_MANAGER` e tirar um gestor de lá (manter a mesma role
passa, por isso o PUT edita-lhe nome e telefone). Num gestor, `authUserId` e `email` vêm `null`.

## Perfil (`ProfileController`, `/profile`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/profile/agents` | autenticado |
| GET | `/profile/myprofile` | autenticado |
| PUT | `/profile/updateNamePhone` | autenticado |
| PUT | `/profile/updateEmail` | autenticado |
| PUT | `/profile/updatePassword` | autenticado |

> 🧹 **Fotos de perfil eliminadas por completo a 2026-09-16** (`V35`): saíram os 4 endpoints de
> foto daqui (`POST/GET/DELETE /{authUserId}/photo`, `POST /photo-url`) e o `PUT
> /employees/{id}/avatar` acima. O substituto são as iniciais do nome — já era o fallback nos 3
> sítios que mostravam a foto. `ProfileDTO`, `AuthResponse.UserData` e `EmployeeResponseDTO` (os
> dois, `dto/employee` e `dto/admin`) perderam o campo `photoUrl`; `Profile`/`profile` perderam as
> colunas `photo_url`/`photo_bucket`/`photo_key`. Os objetos já gravados em
> `private/profilephoto/**` no Supabase Storage não foram apagados — são poucos e apagam-se à mão.

## Projetos / Empreendimentos (`EnterpriseController`, `/enterprises`)

O domínio "projeto" do Worksite — os nomes `enterprise`/`enterprises` foram mantidos do projeto de origem para minimizar risco de migração.

Desde a `V23`, o projeto tem dois campos que existem **só para a paridade com o Excel da
Vilatro**: `slug` (o nome exato da pasta `Empreendimentos\<Obra>\` no vault, com espaços e
acentos — `"Vila Petrus"`) e `isTest` (`false` por omissão; marca as obras que existem só para
experimentar). Entram no `POST`/`PUT` e no `PATCH /enterprise-relations/{id}/overview`
(desde 2026-09-07 — antes o overview só editava nome/referência/tipo/estado), e saem em todas
as respostas, incluindo a do próprio overview. No `PATCH`, enviar `slug: ""` limpa a coluna; um
`slug` ausente do corpo não lhe toca. O `slug` é **único quando preenchido** — o segundo
projeto com o mesmo slug é recusado com `ENT_032`, porque dois projetos a apontar para a mesma
pasta tornariam ambígua qualquer importação ou exportação. Ver [[excel-parity.md]] §2.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/enterprises` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| GET | `/enterprises/active` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| GET | `/enterprises/basic` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| GET | `/enterprises/search` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| GET | `/enterprises/{id}` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| GET | `/enterprises/{id}/basic` | `ADMIN`, `EMPLOYEE` ou `ACCOUNTANT` |
| POST | `/enterprises` | `ADMIN` (multipart) |
| PUT | `/enterprises/{id}` | `ADMIN` |
| DELETE | `/enterprises/{id}` | `ADMIN` |
| POST | `/enterprises/{id}/addPhotos` | `ADMIN` |
| POST | `/enterprises/{id}/photos/banner` | `ADMIN` |
| DELETE | `/enterprises/{id}/photos/banner` | `ADMIN` |
| PATCH | `/enterprises/{id}/media/{mediaId}` | `ADMIN` |
| DELETE | `/enterprises/{id}/media/{mediaId}` | `ADMIN` |

> 🧹 **Escrita restringida a `ADMIN` a 2026-09-22** — até aí, `EnterpriseController` e
> `EntrepriseRelationsController` eram os únicos controllers sensíveis da app sem nenhum
> `@PreAuthorize`: qualquer `EMPLOYEE` podia criar, editar e **apagar** um projeto inteiro. A
> leitura (`GET`) continua aberta a todas as roles — com `@PreAuthorize` explícito desde a `V47`. Ver `notes/roadmap/pre-deploy-security.md`.

> O `GET /enterprises` (`EnterpriseListDTO`) traz `budgetTotal` além do `totalInvestment`: é o
> mesmo número que o cabeçalho da página do orçamento (`BudgetTreeDTO.budgetTotal`, mesma regra
> de rollup — `ConstructionBudgetItemService.budgetTotalsByEnterprise`), e é o que a lista de
> projetos mostra como "Investimento" desde 2026-09-18. O `totalInvestment` escrito à mão na obra
> divergia do orçamento importado; fica só no cartão Financeiro da edição. `null` numa obra sem
> rubricas.
>
> Desde 2026-11-23, `GET /enterprises/{id}` (`EnterpriseFullResponseDTO`) traz também `budgetTotal` (a mesma soma, `null` sem orçamento) e, **com orçamento, `totalInvestment` vem já igual a ele**. Sem folha de orçamento o investimento escreve-se à mão (`PATCH /enterprise-relations/{id}/finance`); com folha, esse PATCH **ignora** o `totalInvestment` e o campo fica só de leitura no cartão Financeiro.
>
> Desde 2026-09-24, o mesmo DTO traz também `lots` (`BudgetLotOptionDTO[]`, só `id`+`name`, sem os
> números do orçamento) — vazio (nunca `null`) numa obra sem lotes. É o que alimenta o seletor de
> lote no `TransferInvoiceDrawer`: depois de escolher a obra de destino, se ela tiver lotes, escolhe-se
> também um (opcional). Depois de a transferência correr, o lote grava-se com `PATCH /construction-invoices/{id}/budget`
> (ver a tabela de rotas de faturas); sem lote escolhido, a fatura fica sem lote até ser classificada.

### Relações do projeto (`EntrepriseRelationsController`, `/enterprise-relations/{id}`)

| Método | Rota | Acesso |
|---|---|---|
| POST | `/enterprise-relations/{id}/location/upsert` | `ADMIN` |
| DELETE | `/enterprise-relations/{id}/location` | `ADMIN` |
| PATCH | `/enterprise-relations/{id}/overview` | `ADMIN` |
| PATCH | `/enterprise-relations/{id}/dates-areas` | `ADMIN` |
| PATCH | `/enterprise-relations/{id}/finance` | `ADMIN` |

> 🧹 **`constructionCompany`/`architect` mudaram do `finance` para o `overview` a 2026-09-16**
> (`EditOverViewCardDTO`/`FinanceCardDTO`) — o Financeiro ficou só com valores e moeda; construtora e
> arquiteto entram junto do resto dos dados descritivos do projeto.

## Orçamento de Construção (`ConstructionBudgetItemController`, `/construction-budget`)

Árvore de rubricas do orçamento de obra (profundidade livre via `parentId`) — ver
[[database.md]] para o modelo e o significado de `rowKind`. Desde a `V39` um projeto tem **vários orçamentos, um por lote** (edifício): a árvore, a importação e a zona de recuperação são por lote (`budgetId`); a árvore do projeto (`/enterprise/{id}`) e a pesquisa (`/enterprise/{id}/search`) continuam a cobrir a vila inteira.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/construction-budget/enterprise/{enterpriseId}/budgets` | `ADMIN` ou `EMPLOYEE` — os lotes, com `budgetTotal`/`spentTotal`/`itemCount` de cada |
| POST | `/construction-budget/enterprise/{enterpriseId}/budgets` | `ADMIN` — criar lote `{name}` (`BUDGET_016` se o nome se repetir no projeto) |
| PATCH | `/construction-budget/budgets/{budgetId}` | `ADMIN` — renomear `{name, sortOrder?}`. O `sortOrder` grava-se tal como vem, sem mexer nos outros lotes — para reordenar, a rota abaixo |
| PUT | `/construction-budget/enterprise/{enterpriseId}/budgets/order` | `ADMIN` — a ordem dos lotes `{budgetIds: [...]}`, do primeiro para o último; renumera `sortOrder` de 0 em diante e devolve a lista. Lotes que a lista não refira ficam no fim, pela ordem que tinham; id de outra obra, eliminado ou repetido → `BUDGET_015` |
| DELETE | `/construction-budget/budgets/{budgetId}` | `ADMIN` — apaga o lote e as rubricas (hard delete); `BUDGET_017` se alguma tiver despesas |
| GET | `/construction-budget/budgets/{budgetId}/tree` | `ADMIN` ou `EMPLOYEE` — a árvore de um lote com agregados (a página do orçamento) |
| GET | `/construction-budget/enterprise/{enterpriseId}` | `ADMIN` ou `EMPLOYEE` — a vila inteira: as árvores de todos os lotes lado a lado (a exportação e o seletor de rubricas) |
| GET | `/construction-budget/items/{id}` | `ADMIN` ou `EMPLOYEE` — um nó e a sua sub-árvore |
| POST | `/construction-budget/items` | `ADMIN` |
| PUT | `/construction-budget/items/{id}` | `ADMIN` |
| PATCH | `/construction-budget/items/{id}/move?parentId=&sortOrder=` | `ADMIN` — reordenar / mudar de rubrica-mãe. `sortOrder` é a **posição final** entre os irmãos vivos (0 = primeira; omitido = último) — desde 2026-09-17, antes era "antes de quem tiver esse sortOrder" e o "Descer" não mexia |
| DELETE | `/construction-budget/items/{id}` | `ADMIN` — soft delete da sub-árvore (ver abaixo) |
| GET | `/construction-budget/budgets/{budgetId}/deleted` | `ADMIN` — a zona de recuperação do lote |
| PATCH | `/construction-budget/items/{id}/recover` | `ADMIN` — repõe a rubrica e a sub-árvore eliminada junto |
| POST | `/construction-budget/budgets/{budgetId}/import?dryRun=&replace=` | `ADMIN` — multipart `file` (.xlsx), lê a 1.ª folha; `replace` só apaga **este** lote |
| GET | `/construction-budget/enterprise/{enterpriseId}/export/summary` | `ADMIN` ou `EMPLOYEE` — o que a exportação vai escrever (contagens, avisos, nome do ficheiro) |
| GET | `/construction-budget/enterprise/{enterpriseId}/export?sheets=BUDGET,EXPENSES,COMPARISON` | `ADMIN` ou `EMPLOYEE` — o `.xlsx` (binário, `Content-Disposition: attachment`) |
| GET | `/construction-budget/enterprise/{enterpriseId}/export/zip?sheets=…[&budgetId=&docs=&docsBudgetId=&invoiceIds=]` | `ADMIN` ou `EMPLOYEE` — a pasta da obra: `<slug>.zip` com o `.xlsx` e `Faturas/Lançadas/*` (documentos com o nome do vault, §7), em streaming. Com os parâmetros opcionais, o livro de um lote e/ou um recorte dos documentos — e **outro nome** |
| GET | `/construction-budget/budgets/{budgetId}/export?sheets=BUDGET,EXPENSES,COMPARISON` | `ADMIN` ou `EMPLOYEE` — **um lote** em ficheiro próprio: `[TESTE - ]Orçamento - <Obra> - <Lote>.xlsx`, com as mesmas folhas do export da obra recortadas a esse lote |

> 🧹 **`DELETE` passou a soft delete a 2026-09-16** (`V36`, coluna `deleted_at`). Bloqueado com
> `BUDGET_013` se houver despesas em **qualquer** nó da sub-árvore (mover ou apagar as despesas
> primeiro); sem elas, marca `deleted_at` na rubrica e em toda a sub-árvore — nunca a linha em si.
> Uma rubrica eliminada deixa de aparecer em `GET` da árvore/pesquisa, deixa de aceitar despesas
> novas e o seu `code` fica livre para reutilização. A purga real (hard delete, cascata na BD) só
> corre **30 dias depois**, por job agendado (`ConstructionBudgetItemPurgeConfig`, 3h da manhã) — a
> janela é a zona de recuperação. `GET .../deleted` devolve `{id, code, name, rowKind, deletedAt,
> purgeAt}`, mais recente primeiro; `purgeAt = deletedAt + 30 dias`, para o cliente não embutir a
> regra. `PATCH .../recover` volta à mãe original se ela ainda existir e não estiver eliminada, ao
> topo (sem mãe) caso contrário; se o `code` entretanto foi reutilizado por outra rubrica → `BUDGET_014`
> se a rubrica não estava eliminada, `BUDGET_010` (`BUDGET_DUPLICATE_CODE`) se o código colidir.

**Agregados por nó** (nos `GET`): `rolledUpBudget` soma o `totalPrice` das **folhas** da
sub-árvore — somar todos os nós duplicaria, porque o Excel guarda o total do capítulo na
própria linha *e* o detalhe por baixo. `budgetMismatch` fica a `true` quando o total escrito
na linha não bate certo com essa soma, e `budgetVariance` diz de quanto
(`totalPrice − rolledUpBudget`; `null` quando não há os dois lados para comparar). Junta-se
`spentTotal`, `remaining`, `percentSpent`, `overBudget`, `expenseCount`, `ownExpenseCount`,
`missingInvoiceCount`, `pendingAccountantCount` e `pendingAccountantTotal`.

O `spentTotal` desce a árvore ao contrário do orçamento (desde 2026-09-21): uma despesa lançada
numa rubrica **com sub-rubricas** aparece repartida em **partes iguais** por elas — 15 € na `4.3`
mostram 5 € em cada uma de `4.3.1`, `4.3.2` e `4.3.3`, e assim sucessivamente até às folhas. A
despesa fica gravada na `4.3` (`construction_expense` não muda, e o Excel continua a vê-la só na
`4.3`); é só a leitura que reparte, e o `spentTotal` da `4.3` volta a ser a soma das filhas, por
isso nada conta duas vezes. Só rubricas e títulos com rubricas lá dentro recebem parte — as notas
não. A divisão é a 2 casas e a diferença de arredondamento vai toda para a **última** filha
(10 € por 3 → 3,33 / 3,33 / 3,34), para a soma ser exatamente o valor lançado. `expenseCount` e
`ownExpenseCount` **não** se repartem — continuam a contar onde a despesa está. O `GET` de um nó
isolado constrói a árvore inteira por causa disto: a parte que herda dos pais só se conhece a partir
da raiz. (`BudgetSpentDistributionTest`.)

O `BudgetTreeDTO` traz ainda `enterpriseName` — o cabeçalho da página precisa dele e sem isso
seria uma segunda chamada a `/enterprises/{id}` só para o título. Repete os totais do projeto
inteiro e acrescenta `overBudgetCount` / `overBudgetAmount`. Estes contam apenas as rubricas **mais acima** de cada ramo em
derrapagem: se um capítulo passou do orçamento, conta o capítulo e não também cada rubrica
lá dentro — somar os dois contaria a mesma derrapagem duas vezes.

**Datas**: gravar uma rubrica com `startDate`/`endDate` cujos ascendentes não a tenham devolve
`datePropagationHints` em vez de propagar em silêncio; o cliente reenvia com
`propagateStartDate`/`propagateEndDate` a `true` para aplicar.

**Importação**: `dryRun=true` (omissão) devolve a árvore que *seria* criada, com avisos
(índices repetidos, células de texto em colunas numéricas, rubricas sem descrição) e a
reconciliação contra a linha `TOTAL` do Excel — sem gravar nada. Com `dryRun=false` grava, e
exige `replace=true` se o projeto já tiver orçamento. O cabeçalho aceita `Art` **ou** `Rubrica`
na coluna A (desde 2026-09-17 — é o nome que o vault usa e que a exportação escreve), e **as restantes
colunas resolvem-se pelo nome do cabeçalho** (`Descrição`, `Un.`, `Quant`, `Preço Un`, `Preço total`,
`Obs.`), com a posição do orçamento do empreiteiro como fallback só se o cabeçalho não tiver nomes conhecidos (as colunas ausentes num cabeçalho reconhecido ficam vazias) — a "Orçamento inicial" do vault tem só
`Rubrica | Descrição | Preço total`. Ver [[excel-parity.md]] §6.

**Exportação** (2026-09-17, fase 6 lado app → Excel — o contrato é [[excel-parity.md]] §9):
`sheets` é um conjunto de `BUDGET` ("Orçamento inicial"), `EXPENSES` ("Despesas") e
`COMPARISON` ("Orçamento vs Gasto" **+** "Rubricas", gerada sempre). `COMPARISON` arrasta
`EXPENSES` — o painel é todo fórmulas `SUMIF` sobre a `TabelaDespesas`/`TabelaRubricas` e sem
elas dava `#NAME?`. Regras: `BUDGET_026` sem folhas; `BUDGET_027` se a obra não tiver rubricas
vivas e se pedir `BUDGET` ou `COMPARISON` (`EXPENSES` sozinha exporta sempre, mesmo sem faturas);
Uma obra **sem slug fica com um** ao passar por qualquer dos dois endpoints (nome limpo, sufixo numérico
em colisão — [[excel-parity.md]] §2); por isso nenhum deles é `readOnly`. `BUDGET_028` se o POI falhar a escrever. Uma obra `is_test` **exporta** (para se poder testar o
próprio exportador), mas o ficheiro leva o prefixo `TESTE - `. O nome vai em
`filename*=UTF-8''…` porque os slugs têm acentos e espaços — o cliente tem de descodificar esse
parâmetro, não o `filename=` cru. `GET …/export/summary` devolve o `BudgetExportSummaryDTO`
(`fileName`, `hasBudget`, contagens de rubricas/faturas/linhas, `unclassifiedInvoiceCount`,
`manualExpenseCount`, `creditNoteCount`, `partialPaymentCount`, `missingNumberCount`,
`needsReviewCount`, `warnings`, `documents`) — é o passo 2 do modal, antes do download.

**Rate limiting** (`/export`, `/export/zip` e `/budgets/{id}/export`, desde 2026-09-22): por utilizador
autenticado, não por IP — `RATE_LIMIT_EXPORT_USER` pedidos (default 10) por
`RATE_LIMIT_EXPORT_WINDOW_MIN` minutos (default 10); acima disso, `429` com `errorCode: "ERR_011"`.
`/export/summary` e a árvore normal ficam de fora (não fazem streaming pesado nenhum). Ver
`ExportRateLimitFilter`.

**Um lote em ficheiro próprio** (`GET /construction-budget/budgets/{budgetId}/export?sheets=`, desde
2026-10-01): `[TESTE - ]Orçamento - <Obra> - <Lote>.xlsx`. Aceita o **mesmo `sheets`** do export da
obra e as mesmas regras (`COMPARISON` arrasta `EXPENSES`; `BUDGET_EXPORT_NO_SHEETS` sem nenhuma;
`BUDGET_EXPORT_NO_BUDGET` se o lote não tiver rubricas). Não há variante `.zip`: o zip é a pasta da obra.

O ficheiro é uma **fatia** do da obra, não um formato à parte — o modelo carrega-se inteiro e
recorta-se ao lote (`narrowToLot`), por isso o escritor é o mesmo e as folhas não podem divergir
entre os dois exports:

- a folha do orçamento é a do lote, com o nome `Orçamento - <Lote>` (logo reimportá-la para o mesmo
  lote volta a encontrá-la pelo nome);
- na "Despesas" e no painel entram **só as linhas das rubricas desse lote**, mais as faturas **por
  classificar cujo lote (`construction_invoice.budget_id`) é este**. As dos outros lotes e as faturas
  por classificar sem lote ficam de fora, com um aviso que diz quantas linhas caíram, porque o total da
  "Despesas" deixa de ser o da obra. A regra é a mesma numa obra com um só lote com rubricas (desde
  2026-11-03), e é a dos PDFs do mesmo lote. O ficheiro de um lote **vazio** não leva as faturas classificadas do
  outro lote, que antes levava;
- a coluna `Rubrica` **mantém** o prefixo `<Lote> · `, apesar de haver um só lote no ficheiro: é o que
  mantém as linhas inequívocas se o ficheiro for reimportado numa obra com vários lotes (o
  `DespesasExcelImportService` recusa-se a adivinhar o lote) e o que faz as `SUMIFS` do painel bater.
  Por isso o modo "multi-lote" do escritor fica **ligado** (coluna `Lote` na `TabelaRubricas`).

> Exceção: numa obra de **um só lote**, o `load` sai como antes da `V39` — não marca o lote em nada e
> as etiquetas não levam prefixo. Aí o ficheiro do lote mantém-se no modo de um lote (folha
> `Orçamento inicial`, sem coluna `Lote`), coerente com as etiquetas; só o **nome do ficheiro** leva o
> lote. Filtrar pelo nome do lote nesse caso apagaria tudo — ver o ramo em `narrowToLot`.

> ⚠️ Este endpoint **não substitui** o `/enterprise/{id}/export`. Esse é o livro da obra que alimenta o
> vault Excel — um ficheiro por obra, uma folha `Orçamento - <Lote>` por lote ([[excel-parity.md]] §9) —
> e partí-lo em ficheiros obrigaria a mudar o lado do Excel, decisão que se escreve em
> `Vilatro\Decisões.md` e não aqui. O endpoint do lote existe **a par** dele, para o caso de levar um
> lote só (é como os orçamentos circulam com os empreiteiros).

> **Levar o Excel e os PDFs de uma vez** (desde 2026-10-02): o `/export/zip` aceita quatro
> parâmetros **opcionais** — `budgetId` (o livro de **um lote** em vez do da obra), e `docs` +
> `docsBudgetId` + `invoiceIds` (que documentos levar, com os mesmos âmbitos do
> `/construction-invoices/.../documents/zip`). São duas escolhas independentes: o livro e os
> documentos.
>
> ⚠️ **Sem nenhum deles — ou com `docs=ALL` — nada muda**: o pedido segue o caminho de sempre e
> devolve a pasta da obra do vault, `<slug>.zip`, descrita a seguir. **Qualquer outra combinação
> leva sufixo no nome** (`<slug> - Lote 3.zip`, `- Por classificar`, `- N selecionadas`,
> `- Associadas`), porque já não é a pasta do vault e extrair duas coisas diferentes com o mesmo
> nome por cima uma da outra é a maneira de perder a boa. Há teste a fixar as duas vias.
>
> **Onde ficam os documentos**: um zip que leva livro é uma pasta → `Faturas/Lançadas/`; um download
> **só** de documentos é plano → raiz. É a única regra a decorar entre os dois endpoints.

**Zip da pasta da obra** (`GET …/export/zip?sheets=`, desde 2026-09-20): o mesmo `sheets` e as
mesmas regras do `/export`, mas devolve `application/zip` com o nome `[TESTE - ]<slug>.zip` e, na
raiz, `Despesas - <slug>.xlsx` + `Faturas/Lançadas/<ficheiro>` — extrai-se em `Empreendimentos\<slug>\`
e fica a estrutura exata do vault ([[excel-parity.md]] §7). Os nomes dos ficheiros decidem-se em
`InvoiceDocumentsExportService.plan` (dentro da transação): um `original_filename` que **já obedeça**
a `^\d{8}(-\d{8})?_<nº>_<resto>.<ext>` sem espaços (os 206 migrados do vault) mantém-se tal e qual;
os outros (uploads feitos na app) recebem `<aaaammdd>_<nº sanitizado>_<FornecedorCamelCase>[_pN].<ext>`
— sem nº é `SEM-N` + descrição, sem data é a data do upload com aviso, `_pN` vem de `kind=PAGE` +
`page_number`, e um nome repetido fica `_2`, `_3` (nunca sobrepõe; listado nos avisos). Miniaturas e
comprovativos de pagamento (`payment.proof_*`) ficam de fora. Os bytes vêm do Storage **um a um,
enquanto a resposta se escreve** (`StreamingResponseBody`; `spring.mvc.async.request-timeout=10m`) —
um documento que o Storage não devolva não aborta o download: fica de fora e listado em
`Faturas/Lançadas/_EM-FALTA.txt` dentro do zip. `documents` no summary: `{ documentCount,
invoicesWithoutDocument, renamedCount, warnings[] }`.

## Despesas de Construção (`ConstructionExpenseController`, `/construction-expenses`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/construction-expenses/budget-item/{budgetItemId}` | `ADMIN` ou `EMPLOYEE` — lista de uma rubrica |
| GET | `/construction-expenses/enterprise/{enterpriseId}` | `ADMIN` ou `EMPLOYEE` — lista plana do projeto, paginada |
| GET | `/construction-expenses/{id}` | `ADMIN` ou `EMPLOYEE` |
| POST | `/construction-expenses` | `ADMIN` — JSON, sem documento |
| PUT | `/construction-expenses/{id}` | `ADMIN` |
| DELETE | `/construction-expenses/{id}` | `ADMIN` |

**Deixou de haver upload aqui.** O ficheiro, a leitura do QR e o envio para a contabilidade
passaram para `/construction-invoices` (secção seguinte), porque a fatura existe antes de se
saber a que rubrica pertence. O que resta neste controlador são os lançamentos feitos à mão,
sem documento — o corpo é JSON, já não multipart, e os antigos `POST /scan-invoice` e
`PATCH /{id}/accountant` não existem.

Só rubricas com `rowKind = ITEM` aceitam despesas (`EXPENSE_009` caso contrário).

A despesa que nasceu de uma fatura traz o objeto `invoice` (`ExpenseInvoiceRefDTO`) com
fornecedor, número, ATCUD, data, miniatura assinada e estado na contabilidade — incluindo
`sentToAccountantByRole` (`ADMIN`/`EMPLOYEE`/`ACCOUNTANT` em cru, o cliente é que traduz o rótulo). Vem a
`null` quando o lançamento foi feito à mão: é assim que o cliente distingue "não tem fatura"
sem ter de adivinhar por campos vazios. O documento completo pede-se a
`GET /construction-invoices/{id}`, e só quando alguém o abre.

**`expenseDate` é a data da fatura, não a de registo** (`createdAt`). É obrigatória, e é
sobre ela que assentam os filtros e qualquer mapa mensal — sem esta separação, lançar
faturas atrasadas em bloco atirava-as todas para o mês em que foram escritas na app.

A lista plana (`/enterprise/{id}`) é a vista de quem trata da contabilidade e aceita filtros
opcionais e cumuláveis, `Page` com 20 por omissão ordenada por `expenseDate` descendente:

| Parâmetro | Efeito |
|---|---|
| `from` / `to` | intervalo de `expenseDate` (ISO `AAAA-MM-DD`) |
| `sentToAccountant` | `false` → o que falta enviar |
| `hasInvoice` | `false` → lançado sem documento anexado |
| `q` | procura no nome e descrição da despesa e no índice e nome da rubrica |

## Faturas de obra (`ConstructionInvoiceController`, `/construction-invoices`)

A fatura é o **registo**; os ficheiros são 0..N documentos seus e a despesa é a sua afetação a
uma rubrica. Registo e classificação estão separados porque **são momentos diferentes**: quem
chega da obra com quinze faturas carrega-as todas sem decidir nada, e classifica depois. Uma
fatura sem despesa associada (`allocated: false`) é o que está por classificar — é essa a caixa
de entrada.

| Método | Rota | Acesso |
|---|---|---|
| POST | `/construction-invoices/preview?enterpriseId=&scope=` | `ADMIN` ou `EMPLOYEE` (`scope` ≠ `PROJECT` só `ADMIN`/`ACCOUNTANT`) — lê o QR e verifica duplicados, não grava nada. Sem `scope` = `PROJECT` e `enterpriseId` obrigatório; `COMPANY`/`UNIDENTIFIED` não levam obra |
| POST | `/construction-invoices?enterpriseId=&scope=&budgetId=` | idem ao preview — multipart `file`; devolve `201`. `budgetId` (desde 2026-10-12, opcional) é o lote da fatura, só em `PROJECT` (senão `INVOICE_SCOPE_NOT_ALLOCATABLE`) e tem de ser um lote vivo da obra (senão `BUDGET_LOT_NOT_FOUND`); sem ele a fatura fica por classificar, como antes |
| POST | `/construction-invoices/register` | `ADMIN` — regista uma fatura **sem ficheiro** (JSON, não multipart); devolve `201` |
| POST | `/construction-invoices/import-excel?scope=&enterpriseId=&dryRun=` | `ADMIN` — multipart `file` (o `Despesas - <Obra>.xlsx` do vault) + parte `answers` (JSON, opcional). Importa a folha "Despesas"; ver [[#Importar a folha "Despesas" do Excel (fase 6)]] |
| POST | `/construction-invoices/{id}/documents` | `ADMIN` ou `EMPLOYEE` — multipart `file`, **junta** mais um documento; devolve `201` |
| DELETE | `/construction-invoices/{id}/documents/{documentId}` | `ADMIN` — remove **um** documento; devolve `204` |
| GET | `/construction-invoices/unidentified` | `ADMIN` — a quarentena, paginada, pela data da fatura, mais recentes primeiro (por omissão; `sort=createdAt,asc`… como na lista de obra) |
| GET | `/construction-invoices/company` | `ADMIN` — despesas da empresa, paginadas, pela data da fatura, mais recentes primeiro (idem) |
| GET | `/construction-invoices/search?q=&enterpriseId=&scope=&supplierNif=&paymentStatus=&size=` | `ADMIN`, `ACCOUNTANT` — **pesquisa global** (o modal Ctrl+K do header): todas as obras, a empresa e a quarentena, notas de crédito incluídas, sem obras `is_test` nem eliminadas. Ver [[#Pesquisa global de faturas]] |
| GET | `/construction-invoices/search/totals-summary?q=&enterpriseId=&scope=&supplierNif=&paymentStatus=` | `ADMIN`, `ACCOUNTANT` — o mesmo `{ count, total, paidCount, paid, outstandingCount, outstanding, withoutTotalCount, overdueCount, overdue }` do `totals-summary` da obra, com a mesma conta, sobre **tudo** o que a pesquisa global apanha com estes filtros (sem o limite do `size`). Sem filtro e com texto < 2 caracteres devolve zeros. É o resumo por cima da lista no modal Ctrl+K (2026-11-17) |
| GET | `/construction-invoices/outstanding?enterpriseId=&company=&supplierNif=&dueBucket=&approvedForPayment=&sentToAccountant=&q=&documentStatus=&paymentStatus=&allocationStatus=&from=&to=&minAmount=&maxAmount=&budgetItemId=&page=&size=` | `ADMIN`, `ACCOUNTANT` — "A pagar": as faturas por liquidar de **todas as obras e da empresa**, por ordem de urgência. Ver [[#A pagar: por liquidar em todas as obras]] |
| GET | `/construction-invoices/enterprise/{enterpriseId}` | `ADMIN` ou `EMPLOYEE` — caixa de entrada, paginada. Por omissão `invoiceDate,desc` (sem data no fim) e depois `createdAt,desc` — ver [[#Ordem das listas de faturas]] |
| GET | `/construction-invoices/enterprise/{enterpriseId}/documents/summary?scope=&budgetId=` | `ADMIN` ou `EMPLOYEE` — quantos documentos tem o âmbito (`DocumentsExportSummaryDTO`), sem tocar no Storage |
| GET | `/construction-invoices/enterprise/{enterpriseId}/documents/zip?scope=&budgetId=` | `ADMIN` ou `EMPLOYEE` — os PDFs/fotos num `.zip`, em streaming: `[TESTE - ]Faturas - <Obra>[ - <Lote> \| - Por classificar].zip` |
| GET | `/construction-invoices/enterprise/{enterpriseId}/pending-summary[?budgetId=]` | `ADMIN` ou `EMPLOYEE` — `{ count, total }` das faturas por associar (NC não entram); com `budgetId`, só as desse lote: o contador do botão "Faturas" e o cartão "Por classificar" ao lado do "Gasto" no orçamento. Era `pending-count` (só o número) até 2026-09-18 |
| GET | `/construction-invoices/enterprise/{enterpriseId}/outstanding-summary` | `ADMIN` ou `EMPLOYEE` — **sem uso no Backoffice desde 2026-11-27** (a lista da obra mostra o `totals-summary` sempre, e o "A pagar" dele é este número). `{ count, total, withoutTotalCount }` do que **falta pagar** nas faturas por liquidar, com os mesmos filtros da lista (todos os da tabela "Filtros da caixa de entrada", incluindo os da pesquisa avançada; `outstanding` é sempre true). `total` = Σ (total − NC − pago) sobre **todas** as faturas do filtro, não só a página; as sem total contam em `count`/`withoutTotalCount` e valem 0. É o "Falta pagar X" ao lado do filtro "Por liquidar" (2026-09-21) |
| GET | `/construction-invoices/enterprise/{enterpriseId}/totals-summary` | `ADMIN`, `ACCOUNTANT` — `{ count, total, paidCount, paid, outstandingCount, outstanding, withoutTotalCount, overdueCount, overdue }` com **exatamente** os filtros da lista (incluindo `outstanding`), sobre todas as faturas do filtro. Sem NC como linhas (abatem ao líquido da origem). `total` = Σ líquido; `paid` = Σ pago em todas (inclui parciais, para `total = paid + outstanding`); `paidCount` = liquidadas (líquido − pago ≤ 0, como o filtro `outstanding` — inclui as anuladas por NC); `outstandingCount` inclui as sem total, que valem 0. `overdueCount`/`overdue` (2026-11-27) = das por liquidar **com total**, as que já passaram o vencimento (`InvoiceDueDate`, a mesma regra do `/outstanding`: override, senão data + prazo do fornecedor; sem NIF/ficha/prazo/data não vencem; vencer hoje ainda não conta) e Σ (líquido − pago) delas. É o "Total · Pago · A pagar" da lista de faturas da obra (2026-11-16 só ao filtrar por fornecedor; **sempre**, com ou sem filtros, desde 2026-11-27) |
| GET | `/construction-invoices/unidentified/outstanding-summary?q=&uploadedFrom=&uploadedTo=` · `/company/outstanding-summary` | `ADMIN` — o mesmo para a quarentena e as despesas da empresa |
| GET | `/construction-invoices/enterprise/{enterpriseId}/suggestion?supplierNif=` | `ADMIN` ou `EMPLOYEE` — rubrica sugerida por NIF, sem o porquê (o `rubric-suggestion` por fatura veio substituí-lo); `204` sem histórico |
| GET | `/construction-invoices/{id}` | `ADMIN` ou `EMPLOYEE` — única resposta com `fileUrl` |
| PUT | `/construction-invoices/{id}` | `ADMIN` ou `EMPLOYEE` — correção manual |
| POST | `/construction-invoices/{id}/file` | `ADMIN` ou `EMPLOYEE` — substitui o ficheiro, relê o QR |
| POST | `/construction-invoices/{id}/rescan` | `ADMIN` ou `EMPLOYEE` — relê o QR do ficheiro arquivado e repõe os campos fiscais |
| GET | `/construction-invoices/{id}/rubric-suggestion` | `ADMIN` ou `EMPLOYEE` — rubrica sugerida **com o porquê**; `204` sem histórico |
| PATCH | `/construction-invoices/{id}/budget?budgetId=` | `ADMIN` — define o lote da fatura antes de a classificar; sem `budgetId` limpa-o. Recusa com `INVOICE_052` se já tiver despesas (exceto para fixar o lote que elas já têm) |
| PATCH | `/construction-invoices/{id}/allocate?budgetItemId=` | `ADMIN` — liga a **uma** rubrica, cria o lançamento. Obra de vários lotes sem lote na fatura → `INVOICE_051`; rubrica de outro lote → `INVOICE_050` |
| POST | `/construction-invoices/{id}/expenses/split` | `ADMIN` — reparte por N rubricas, substituindo a repartição atual |
| POST | `/construction-invoices/batch-allocate` | `ADMIN` — N faturas → 1 rubrica, melhor esforço (resultado por fatura) |
| DELETE | `/construction-invoices/{id}/allocate` | `ADMIN` — desfaz **todas** as linhas, devolve à caixa de entrada |
| PATCH | `/construction-invoices/{id}/notes` | `ADMIN` ou `EMPLOYEE` — corpo `{ "notes": "…" }` (máx. 2000; vazio apaga); só mexe na nota, ao contrário do `PUT` |
| PATCH | `/construction-invoices/{id}/due-date` | `ADMIN` — corpo `{ "dueDate": "2026-11-30" }`; escreve o **vencimento manual**, que prevalece sobre o calculado. `null` apaga-o e a fatura volta ao prazo do fornecedor. Numa nota de crédito → `INVOICE_027`. Ver [[#Vencimento da fatura]] |
| PATCH | `/construction-invoices/{id}/payment-approval?approved=` | `ADMIN` ou `ACCOUNTANT` — aprova a fatura para pagamento (`true`, por omissão) ou retira a aprovação (`false`). Ver [[#Aprovação para pagamento]] |
| PATCH | `/construction-invoices/{id}/accountant?sent=` | `ADMIN` — marca/desmarca enviada ao contabilista |
| DELETE | `/construction-invoices/{id}` | `ADMIN` — apaga fatura, ficheiro, miniatura e lançamento. Paga por uma folha de caixa: apaga também esse pagamento e a despesa da folha fica sem fatura |
| POST | `/construction-invoices/{id}/payments` | `ADMIN`, `ACCOUNTANT` — marca **uma** fatura como paga (multipart: `payment` JSON + `proof` opcional); `201` |
| POST | `/construction-invoices/payments` | `ADMIN`, `ACCOUNTANT` — pagamento **agregado** de N faturas (multipart: `payment` JSON com `invoiceIds[]` + `proof` opcional); `201` se bater, `200` (nada gravado) se o valor não bater |
| DELETE | `/construction-invoices/payments/{paymentId}` | `ADMIN`, `ACCOUNTANT` — anula um pagamento, repõe as faturas; `204`. Um pagamento da folha de caixa (`fromCashSheet`) recusa com `CASH_011` |
| POST | `/construction-invoices/payments/{paymentId}/notes` | `ADMIN`, `ACCOUNTANT` — escreve o pagamento nas notas de cada fatura que ele cobre; `200` |
| PUT | `/construction-invoices/payments/{paymentId}/proof` | `ADMIN`, `ACCOUNTANT` — multipart `proof`: anexa ou substitui a prova de um pagamento já registado; `200` |
| DELETE | `/construction-invoices/payments/{paymentId}/proof` | `ADMIN`, `ACCOUNTANT` — deixa o pagamento sem prova (idempotente); `200` |
| GET | `/construction-invoices/{id}/credit-notes/split-preview?amount=` | `ADMIN` — proposta de repartição negativa de uma NC sobre esta fatura, na proporção das despesas dela; nada gravado |
| POST | `/construction-invoices/{id}/credit-notes` | `ADMIN` — regista uma **nota de crédito** a partir desta fatura (JSON: valor, nº, data, NIF, `expenses[]` confirmadas); `201` |

As três listas (`/unidentified`, `/company`, `/enterprise/{id}`) aceitam `?outstanding=true`
para filtrar só as **por liquidar** — o filtro é aplicado por subquery no servidor, para a
paginação continuar certa. Ver "Pagamentos".

`/unidentified` e `/company` (e os dois `/outstanding-summary`) aceitam também
`?uploadedFrom=YYYY-MM-DD&uploadedTo=YYYY-MM-DD` — a **data de carregamento** (`created_at`),
ambos os dias inclusivos e contados no fuso de Lisboa (`AttendanceZone`), não em UTC. Qualquer um
dos lados pode faltar.

Não há endpoint de lote **de propósito**: o cliente chama o `POST` uma vez por ficheiro
largado, para que cada um tenha o seu resultado e um QR ilegível não estrague os restantes.

O carregamento em massa do Backoffice é em **duas fases**, e usa dois endpoints diferentes de
propósito: "Enviar" chama `POST /preview` para cada ficheiro — lê o QR e verifica duplicados,
mas não toca no Storage nem na base de dados — e só depois de rever o resultado é que
"Guardar" chama o `POST /` de sempre, um por ficheiro. `POST /preview` corre em transação só de
leitura e pode chamar-se quantas vezes for preciso sem custar nada; quem decide gravar é sempre
o `POST /` (que relê e revalida tudo de novo — nunca confia cegamente no que o preview mostrou,
porque outra fatura pode ter entrado entretanto).

O ficheiro sobe sempre por comprimir. O servidor lê o QR da AT a partir do original e só
comprime depois — e só quando a leitura teve sucesso — para guardar em Storage; ver
`InvoiceCompressionService`. Sem QR legível o original fica intacto, para a melhor hipótese
possível numa revisão manual ou num `/rescan` mais tarde.

O upload **nunca falha por dados em falta**. Sem QR legível a fatura entra na mesma, com
`needsReview: true`, e alguém completa os campos depois. A obrigatoriedade de data e total só
aparece no `allocate` (`INVOICE_006`), porque é a despesa que os exige.

`needsReview` e `allocated` são **derivados**, não colunas: com uma fatura por rubrica, um
estado guardado só arriscava ficar dessincronizado.

`thumbnailUrl` vem em todas as respostas; `fileUrl` e o `documents[]` completo só no detalhe (`GET /{id}`). Os campos soltos de ficheiro (`fileUrl`, `thumbnailUrl`, `originalFilename`, `mimeType`, `sizeBytes`, `uploadedBy/Name/At`) **continuam a existir** na resposta e descrevem o **primeiro** documento — é o que mantém o Backoffice a funcionar sem reescrita. Assinar o
documento completo de cada linha de uma lista de 20 seria trabalho deitado fora — quase
nenhum é aberto. Ambas são signed URLs geradas na leitura; a chave de storage nunca sai daqui.

Resposta do upload e do `POST /{id}/file`:

```jsonc
{
  "invoice": { /* ConstructionInvoiceResponseDTO — existe sempre, mesmo sem QR */ },
  "qrRead": true,
  "duplicates": [
    { "invoiceId": "…", "supplierName": "Betão Liz", "invoiceNumber": "FT 2026/114",
      "invoiceDate": "2026-01-15", "totalAmount": 14760.00,
      "budgetItemCode": "4.2.1", "budgetItemName": "Sapatas Isoladas" }
  ],
  "warnings": []
}
```

### A fatura é o registo, não o ficheiro

Desde a fase 1 da paridade com o Excel (`V23`–`V29`), a fatura **é** o registo e os ficheiros
são 0..N documentos seus (`documents[]` na resposta). Isto desbloqueia os dois casos que o
vault da Vilatro tem todos os dias e que eram impossíveis enquanto a fatura *era* um ficheiro:
a fatura que ainda não tem documento nenhum, e a que tem mais do que um (a foto tirada na obra
**e** o PDF do fornecedor). Ver [[database.md]] e [[faturas-modelo-alvo.md]] §2.2.

Três campos novos comandam o comportamento:

| Campo | Valores | O que decide |
|---|---|---|
| `scope` | `PROJECT` · `COMPANY` · `UNIDENTIFIED` | Onde a fatura vive. `PROJECT` **exige** `enterpriseId`; os outros dois **proíbem-no** (daí `enterpriseId` ser agora nullable). Uma fatura fora de `PROJECT` não pode ser associada a uma rubrica (`INVOICE_013`) |
| `documentStatus` | `ARCHIVED` · `MISSING` · `TO_PRINT` · `TO_REQUEST` | O que se passa com o papel. **Segue o papel**: passa a `ARCHIVED` ao juntar um documento, volta a `MISSING` ao largar todos — por isso `POST /register` recusa `ARCHIVED` (`INVOICE_017`) |
| `documentType` | `INVOICE` · `CREDIT_NOTE` | Uma nota de crédito tem de apontar (`relatedInvoiceId`) para a fatura que corrige. A lógica entrou na fase 3: NC ligada a uma fatura lançada, líquido = total − Σ NC, despesas negativas (ver "Notas de crédito") |

`POST /register` é a única entrada de fatura que **não é multipart**: recebe JSON
(`InvoiceRegisterDTO` — `scope` obrigatório, `enterpriseId`, campos fiscais, `description`,
`documentStatus`, `possibleEnterprises`, `askWhom`, `notes`) e devolve o
`ConstructionInvoiceResponseDTO`. O par `scope`/`enterpriseId` é validado **no serviço** e não
só pelo check da base de dados, para o erro sair com mensagem legível (`INVOICE_014`,
`INVOICE_015`, `INVOICE_016`) em vez de uma violação de constraint.

`POST /{id}/documents` acrescenta e `DELETE /{id}/documents/{documentId}` (só `ADMIN`) tira **um** —
apaga o ficheiro e a miniatura do Storage, e se era o último documento a fatura volta a
`documentStatus = MISSING`. `POST /{id}/file` **substitui** (larga todos os documentos e
põe um só no lugar — comportamento antigo, mantido). No `documents`, se o QR do ficheiro novo
trouxer dados que divergem dos que a fatura já tem, o resultado traz `qrDivergences` e **nada é
sobreposto**: só os campos vazios são preenchidos.

`GET /unidentified` e `GET /company` são **só `ADMIN`** (o `NavLink` do Backoffice também tem
gate, mas o gate real é este). Desde 2026-11-13 a quarentena ordena como as outras listas ([[#Ordem das listas de faturas]]); antes era por `createdAt` ascendente,
"quanto mais tempo lá está, mais urgente é". Mostra `possibleEnterprises` e `askWhom`, as duas
notas em texto livre de quem recebeu a fatura sem saber de quem era.

### Duplicados — bloqueio, em três chaves

Um duplicado é **recusado**, não avisado. `duplicates` vem vazio no upload e no
`POST /{id}/file` justamente por isso: se houvesse um, o pedido não chegava a passar.
Só o `POST /{id}/rescan` ainda o preenche.

A verificação corre com **três chaves**, por ordem de certeza — a mais forte primeiro —
porque servem momentos e falhas diferentes:

| Chave | Quando apanha | Erro |
|---|---|---|
| `checksumSha256` | o ficheiro é byte-a-byte igual a um já carregado — não depende de nada ter sido lido | `INVOICE_012` |
| `invoiceAtcud` | o QR foi lido — é o identificador que a AT atribui ao documento | `INVOICE_010` |
| (`supplierNif`, `invoiceNumber`) | o QR falhou e alguém completou os campos à mão | `INVOICE_011` |

**A unicidade é global desde a `V29`** — não por projeto, como era até à fase 1. Os índices
`uq_invoice_atcud`, `uq_invoice_nif_number` e `uq_invoice_document_checksum` cobrem toda a base
de dados, por isso um documento já carregado numa obra é recusado noutra, na quarentena e nas
despesas da empresa. A mensagem de erro **nomeia onde está a primeira** ("já existe na obra
Vila Petrus", "nas despesas da empresa", "nas faturas por identificar") — sem isso, o bloqueio
seria um beco sem saída para quem não tem acesso à obra onde a fatura ficou. Ver
[[excel-parity.md]] §5.

O checksum existe para o caso em que **nenhuma das outras duas serve**: a mesma foto
carregada duas vezes, sem QR legível em nenhuma das cópias — sem ATCUD nem NIF/número por
onde comparar, o ficheiro entrava sempre. Calculado (SHA-256, hex) a partir dos bytes já em
memória no upload e no `POST /{id}/file`, não custa uma leitura extra.

A segunda chave existe porque a primeira só funciona quando já não é precisa: sem QR legível
não há ATCUD. A terceira existe porque a segunda só funciona quando o ficheiro já mudou de
bytes entre uma cópia e outra (duas fotos diferentes do mesmo papel) — quem completa uma
fatura "por rever" escreve o NIF e o número, raramente o ATCUD, e o mesmo fornecedor não
emite dois documentos com o mesmo número.

O número **não** é comparado por igualdade exata: cada software de faturação formata-o à sua
maneira ("FT 2024/123", "FT2024-123", "ft.2024.123", …), e é escrito à mão dos dois lados da
comparação. `ConstructionInvoiceService.normalizeDocumentNumber` reduz a maiúsculas e só
letras/dígitos antes de comparar — `findByEnterpriseAndSupplierNif` filtra só por fornecedor,
e é o serviço que normaliza e compara em memória. Não se aplica ao ATCUD nem ao checksum:
nenhum dos dois é escrito à mão.

Por isso a verificação por ATCUD e por (NIF, número) corre **no `PUT /{id}` também**, e não só
no carregamento: é na correção manual que uma fatura sem QR ganha identidade pela primeira
vez. Sem isso, completar à mão duas fotografias da mesma fatura criava dois lançamentos
iguais no orçamento. No `PUT` só corre quando a **identidade muda** (ATCUD, NIF ou número) —
de outro modo um duplicado já existente na base bloqueava qualquer edição, incluindo mexer só
nas notas. O checksum não entra no `PUT`: a edição manual não troca o ficheiro, só
`POST /{id}/file` o faz.

Quando o `PUT` recusa por duplicado, o Backoffice não mostra só o toast genérico: oferece logo
um confirm para apagar **esta** fatura (ficheiro e miniatura do Storage, e a linha) — é o caso
normal de quem está a completar uma fatura "por rever" à mão e só aí percebe que já a tinha
carregado antes.

O ATCUD, o par (NIF, número) e o checksum têm ainda uma garantia ao nível da base — os índices
únicos parciais `uq_invoice_atcud`, `uq_invoice_nif_number` (`V29`, globais) e
`uq_invoice_document_checksum` (`V24`, na tabela do documento). A verificação no serviço é
SELECT-depois-INSERT em transações separadas, e o cliente carrega com três pedidos em paralelo —
dois ficheiros iguais em voo ao mesmo tempo passavam os dois. Aconteceu com o ATCUD: duas linhas
gravadas com 20 ms de diferença. Os índices fecham essa janela; o serviço continua a existir para
dar a mensagem legível em vez de uma violação de constraint.

Quando a janela fecha mesmo assim (dois pedidos em voo, nenhum vê o `INSERT` do outro), o
Postgres recusa com um `unique_violation` — e é o `GlobalExceptionHandler` que traduz isso de
volta para a mesma mensagem que o serviço teria dado no caminho normal: reconhece os três índices
pelo nome na exceção do driver (`uq_invoice_atcud` → `INVOICE_010`, `uq_invoice_nif_number` →
`INVOICE_011`, `uq_invoice_document_checksum` → `INVOICE_012`). Sem essa tradução por índice, cai
no genérico `DATABASE_CONSTRAINT_VIOLATION` (`DB_003`) — e foi o que aconteceu, em silêncio, entre
a `V25`/`V29` e 2026-09-18: o handler ainda procurava os nomes antigos por projeto
(`uq_invoice_enterprise_atcud`, `uq_invoice_enterprise_checksum`), já largados. O Backoffice ainda
reduz a corrida do lado do cliente: calcula o SHA-256 de cada ficheiro no browser antes do "Enviar"
e recusa localmente um que já esteja reivindicado por outro do mesmo lote, sem gastar pedido nenhum
ao servidor — mas isso só apanha duplicados dentro do próprio lote, nunca substitui a garantia da
base.

Em `POST /{id}/documents` a procura por checksum é global e **não exclui a própria fatura**: juntar
outra vez um ficheiro que essa fatura já tem dá `INVOICE_012` com a mensagem "Este ficheiro já está
anexado a esta fatura", antes de qualquer escrita no Storage. Até 2026-09-18 excluía-a, o ficheiro
subia ao bucket e só o índice da `V24` o recusava — como `DB_003`, com o ficheiro já órfão.

Filtros da caixa de entrada, todos opcionais e cumuláveis. `Page` com 20 por omissão,
ordenada por `uploadedAt` descendente:

| Parâmetro | Efeito |
|---|---|
| `allocated` | `false` → o que está por classificar (o que o cliente abre por omissão) |
| `needsReview` | `true` → falta a data ou o total |
| `sentToAccountant` | `false` → o que falta enviar |
| `atChapter` | `true` → pelo menos uma linha de repartição aponta para uma rubrica que ainda tem filhas `ITEM` (a mesma regra do `chapter` do ecrã "Classificar" — ver `BudgetItemSearchResultDTO`). Só existe aqui: as outras duas listas não têm rubrica. **O Backoffice deixou de o usar** a 2026-09-21 (o botão "Ao capítulo" saiu: com o gasto de uma rubrica-pai repartido pelas filhas, lançar ao capítulo deixou de esconder dinheiro); o parâmetro fica na API, a tag "capítulo" na coluna Rubrica também |
| `from` / `to` | intervalo de `invoiceDate` (ISO `AAAA-MM-DD`) |
| `q` | procura no nome e NIF do fornecedor, número, ATCUD, descrição, nome do ficheiro, notas, nas **linhas da classificação** (nome, descrição e observações da despesa) e, se se lê como valor, no total exato (`parseSearchAmount`). Desde 2026-11-17 é o mesmo conjunto nas três pesquisas (obra, empresa/quarentena, global) |
| `supplierNif` | NIF exato do fornecedor (a pesquisa avançada escolhe-o do catálogo `/suppliers`) |
| `documentType` | `INVOICE` / `CREDIT_NOTE` |
| `documentStatus` | `ARCHIVED` / `MISSING` / `TO_PRINT` / `TO_REQUEST` |
| `paymentStatus` | `UNPAID` (nada pago) / `PARTIAL` / `PAID` — mais fino do que `outstanding`, que junta os dois primeiros; a mesma conta (pago + NC vs. total) |
| `allocationStatus` | `NONE` / `PROVISIONAL` (com linhas, sem total) / `PARTIAL` (Σ linhas ≠ total) / `COMPLETE` — a regra do `allocationStatus` da resposta, em SQL |
| `minAmount` / `maxAmount` | intervalo de `totalAmount`, inclusive |
| `budgetItemId` | rubrica **e toda a sub-árvore dela** (o serviço resolve os ids das descendentes vivas antes da query; uma rubrica de outra obra ou apagada filtra tudo, não devolve a lista inteira) |
| `budgetId` | lote da fatura (`construction_invoice.budget_id`). **Um ou vários** (desde 2026-11-17): repetido (`budgetId=a&budgetId=b`) ou separado por vírgulas — fatura em qualquer deles. Apanha também as faturas **sem rubrica** — é o que deixa ver as "por classificar" de um lote. Vale também no `outstanding-summary` e no `totals-summary` |

Os últimos oito são a **pesquisa avançada** do Backoffice (2026-09-21, `InvoiceFiltersModal`) e vão
também no `GET …/outstanding-summary`, que aceita exatamente o mesmo conjunto (menos `outstanding`).
No backend chegam todos num `InvoiceSearchFilter`. Os enums vão como texto e a query compara
`cast(coluna as string)`: um parâmetro enum a `null` contra uma coluna `NAMED_ENUM` não tem tipo que o
Postgres consiga inferir. O filtro de rubrica usa um flag `budgetFilter` + lista de ids, porque
"`:lista is null`" não é fiável com coleções em JPQL (`InvoiceSearchFilterTest`).

A sugestão de rubrica é a que as faturas deste fornecedor costumam levar **neste projeto**. É
o que transforma a associação num clique a partir da segunda fatura do mesmo fornecedor.

### Leitura do QR code da AT

Escolheu-se o QR em vez de OCR por ser **determinístico** — obrigatório nas faturas
portuguesas desde 2022, traz os campos fiscais já estruturados, corre offline e a fatura não
sai do servidor. Implementado em `AtInvoiceQrService` com ZXing (descodificação) e PDFBox
(rasterização quando a fatura é PDF; varre até 5 páginas, o QR costuma estar na última).

Do QR saem `supplierNif`, `invoiceNumber`, `invoiceAtcud`, `invoiceDate`, `totalAmount`,
`taxableAmount` e `taxAmount`. O preenchimento **só toca em campos vazios** — correções feitas
à mão não são deitadas fora por se ter substituído a digitalização. O `supplierName` nunca vem
do QR: a AT só declara o NIF do emitente.

A procura é uma escalada, do barato para o caro, em três degraus:

1. **Imagem inteira** (duas binarizações do ZXing).
2. **Mosaico** — só se o primeiro não trouxer um QR da AT: a imagem é recortada em quadros
   sobrepostos, cada um ampliado. Existe para a **fotografia da fatura inteira tirada ao
   telemóvel**, em que o QR ocupa uns 150 px de 1600 — na imagem toda o detetor não o localiza.
3. **Detetor da WeChat** (`WeChatQrCodeService`, `org.bytedeco:opencv`) — só se o mosaico
   também falhar: uma CNN com super-resolução, treinada para QR pequeno/desfocado, em vez de
   só binarizar. Continua em processo, nada sai do servidor. Corre por último por ser o mais
   caro (a primeira chamada por arranque do servidor carrega o modelo, ~15-20 s; feito em
   segundo plano no arranque para não atrasar a primeira fatura real).

Para PDF a escalada é 200 DPI → 300 DPI → mosaico → WeChat, por isso o PDF nascido de um ERP
resolve-se logo no primeiro degrau. Medido contra 19 fotografias reais de faturas: 8 lidas só
com a imagem inteira, 14 com o mosaico, 15 com o detetor da WeChat.

`warnings` assinala documento anulado na AT (campo de estado `"A"`), nota de crédito
(tipo `"NC"`, que abate em vez de somar) e campos ilegíveis. São frases já em português,
prontas a mostrar.

**Sem QR legível** — fornecedor estrangeiro, documento anterior a 2022, impressão gasta —
devolve `qrRead: false`, a fatura entra como `needsReview` e o preenchimento segue manual.
Nunca é erro.

### Correção manual (`PUT /{id}`)

Todos os campos são opcionais: a fatura entra a partir do ficheiro, não deste formulário.

`taxableAmount` e `taxAmount` **não fazem parte do corpo**. São o que o QR da AT declarou, não
campos de edição — enquanto lá estiveram, um `PUT` que os omitisse (como o do próprio
Backoffice, que nunca os mostrou como editáveis) apagava-os à primeira correção de qualquer
outro campo. Corrigir o total à mão não os recalcula: o que lá está é o que a AT recebeu.

Apagar a data ou o total de uma fatura **já associada** é recusado com `INVOICE_006` — o
lançamento ficaria sem os campos que a despesa exige. A despesa que dela nasceu acompanha a
correção, senão o orçamento continuava a somar o valor errado.

### Repor os dados do QR (`POST /{id}/rescan`)

O desfazer de uma correção manual feita por engano. Vai buscar ao Storage o ficheiro que já lá
está, relê o QR e **sobrepõe** os campos fiscais — ao contrário do upload e do
`POST /{id}/file`, que só preenchem o que está vazio. É a única operação em que o QR ganha ao
que foi escrito à mão, porque é exatamente isso que se está a pedir.

Não recebe corpo nem ficheiro: para trocar a digitalização é `POST /{id}/file`. Não toca no
documento nem na miniatura, e **`supplierName` e `notes` ficam intactos** — não vêm do QR, são
escritos por gente.

Devolve o mesmo `InvoiceUploadResultDTO` do upload (com `qrRead: true`, `duplicates` e os
`warnings` do QR). Falha com `INVOICE_008` quando o documento não tem QR da AT legível — nada
é apagado, a fatura fica como estava. Se a fatura já estiver associada e o QR trouxer a data
ou o total ilegíveis, é recusado com `INVOICE_006`, pela mesma razão do `PUT /{id}`. A despesa
associada acompanha os novos valores.

### Códigos de erro

| Código | Quando |
|---|---|
| `INVOICE_001` | Fatura não encontrada |
| `INVOICE_002` | Projeto da fatura não encontrado |
| `INVOICE_003` | Erro ao carregar o ficheiro |
| `INVOICE_004` | Já associada a uma rubrica — desassociar primeiro |
| `INVOICE_005` | Não está associada a nenhuma rubrica |
| `INVOICE_006` | Falta a data ou o total para associar |
| `INVOICE_007` | A rubrica indicada pertence a outro projeto |
| `INVOICE_008` | `rescan` não encontrou QR da AT legível no documento |
| `INVOICE_009` | `rescan` não conseguiu obter o ficheiro original do Storage |
| `INVOICE_010` | já existe uma fatura com este ATCUD (upload, `/file` ou `PUT`) — global desde a `V29`, a mensagem diz onde |
| `INVOICE_011` | já existe uma fatura deste fornecedor com este número (sobretudo no `PUT`) |
| `INVOICE_012` | este ficheiro já foi carregado — igual, byte a byte (upload, `/file` ou `/documents`); global desde a `V24` |
| `INVOICE_013` | fatura da empresa ou por identificar não pode ser associada a uma rubrica |
| `INVOICE_014` | `scope = PROJECT` sem `enterpriseId` |
| `INVOICE_015` | `scope = COMPANY` ou `UNIDENTIFIED` com `enterpriseId` |
| `INVOICE_016` | `scope` desconhecido |
| `INVOICE_017` | `POST /register` com `documentStatus = ARCHIVED` — uma fatura sem ficheiro não está arquivada |
| `INVOICE_018` | o documento indicado não pertence a esta fatura (`DELETE /{id}/documents/{documentId}`) |
| `INVOICE_019` | a fatura já está totalmente paga (`POST /{id}/payments`) |
| `INVOICE_020` | o valor a pagar é superior ao que falta liquidar nesta fatura |
| `INVOICE_021` | pagamento agregado — o valor do movimento é **superior** à soma do que falta pagar. (O caso **inferior** não é erro: resposta `200`, `created=false`, com a lista das faturas a tirar da seleção.) |
| `INVOICE_022` | pagamento agregado com faturas de obras diferentes |
| `INVOICE_023` | pagamento não encontrado (`DELETE /payments/{paymentId}`) |
| `INVOICE_024` | pagamento agregado sem faturas |
| `INVOICE_025` | a prova de pagamento tem de ser PDF ou imagem |
| `INVOICE_026` | uma nota de crédito tem de apontar para uma **fatura**, não para outra NC (sem NC de NC) |
| `INVOICE_027` | as notas de crédito **não se pagam** — reduzem a fatura a que pertencem |
| `INVOICE_028` | a repartição por rubricas não soma o total da fatura (era "NC por várias rubricas fica para a fase 4"; a `V32` tornou-a possível e o código passou a significar o que sobrou) |
| `INVOICE_029` | repartição sem nenhuma rubrica |
| `INVOICE_030` | a mesma rubrica repetida na repartição |
| `INVOICE_031` | transferência para uma obra de teste (`is_test`) |
| `INVOICE_032` | transferência cujo destino é o âmbito/obra onde a fatura já está — na mesma obra, só se o lote também não mudar |
| `INVOICE_033` | `POST /{id}/transfer` sobre uma nota de crédito — a NC segue a fatura de origem, não se transfere sozinha |
| `INVOICE_050` | `PATCH /{id}/allocate` / `expenses/split` / `batch-allocate` — a rubrica é de outro lote do que o da fatura |
| `INVOICE_051` | `PATCH /{id}/allocate` / `expenses/split` / `batch-allocate` — obra de vários lotes e a fatura ainda não tem lote |
| `INVOICE_052` | `PATCH /{id}/budget` — a fatura já tem despesas e o pedido mudaria o lote |
| `INVOICE_053` | `POST /{id}/transfer` com `keepRubrics` — alguma despesa não tem rubrica com o mesmo código no lote de destino |
| `INVOICE_054` | `GET /outstanding/payment-list` — nenhuma fatura aprovada por pagar com estes filtros |
| `INVOICE_034` | inconsistência não encontrada (`GET/POST /invoice-incidents/{id}`) |
| `INVOICE_035` | `POST /invoice-incidents` com uma fatura que não existe |
| `INVOICE_036` | `POST /import-excel` com ficheiro vazio |
| `INVOICE_037` | `POST /import-excel` com ficheiro que não é `.xlsx` |
| `INVOICE_038` | `POST /import-excel` — o POI não conseguiu ler o livro |
| `INVOICE_039` | `POST /import-excel` — o livro não tem a folha esperada: `Despesas` em `PROJECT`/`COMPANY`, `Por identificar` em `UNIDENTIFIED` |
| `INVOICE_040` | `POST /import-excel` — sem linha de cabeçalho (procura-se a célula "Nº Fatura" nas primeiras 20 linhas) |
| `INVOICE_041` | `POST /import-excel` — falta uma coluna obrigatória; a mensagem diz quais |
| `INVOICE_042` | `POST /import-excel` — a folha não tem linhas |
| `INVOICE_043` | `POST /import-excel?dryRun=false` com `errors` por corrigir — nada gravado |
| `INVOICE_044` | `POST /import-excel?dryRun=false` com `questions` por responder — nada gravado |
| `INVOICE_045` | `POST /import-excel?dryRun=false` numa obra `is_test` com um ficheiro que não começa por `TESTE - ` |
| `INVOICE_046` | `POST /import-excel?dryRun=false` — o que ficou gravado não bate com a folha (bug nosso, não erro do Excel); transação anulada |

(`ENT_032` — slug de projeto duplicado — sai do `EnterpriseController`, não daqui; ver [[excel-parity.md]] §2.)

Ficheiro: PDF, JPEG ou PNG, até 25 MB, bucket `documents`, chave
`construction-invoices/{enterpriseId}/…`. A miniatura é um extra — falhar a gerá-la não custa
a fatura, a lista cai num ícone de ficheiro.

### Download dos documentos por âmbito (desde 2026-10-02)

`GET …/documents/zip?scope=ALL|LOT|UNCLASSIFIED[&budgetId=]` devolve **só** os PDFs e fotos, com os
ficheiros na **raiz** do zip e o nome a dizer o âmbito
(`[TESTE - ]Faturas - <Obra>[ - <Lote> | - Por classificar].zip`). Os nomes de cada ficheiro são os
do vault (§7), os mesmos que o zip da pasta da obra usa.

Os âmbitos seguem **dois eixos**, não uma lista plana — e foi achatá-los numa lista que confundiu o
utilizador a 2026-10-02 (escolhia "um lote", vinha vazio, e nada dizia porquê):

1. **está associada a uma rubrica?** — `ASSOCIATED` ou `UNCLASSIFIED`, `ALL` para os dois juntos;
2. **de que lote?** — **só se aplica às associadas**, porque o lote de uma fatura vem das rubricas
   onde está classificada (`expense → budget_item → budget`) e não de um campo dela. Por isso o lote
   é um parâmetro **opcional** do `ASSOCIATED` e não um âmbito à parte.

O `SELECTED` está fora desses eixos de propósito: a lista de faturas já filtra por fornecedor, datas
e estado de pagamento, por isso deixar escolher "estas" dá todos os outros cortes sem inventar aqui
um âmbito por cada um. O `InvoiceDocumentsDownloadModal` desenha exatamente esta forma — o selector
de lote vive **dentro** da opção "já associadas".

| `scope` | O que leva |
|---|---|
| `ALL` | todas as faturas da obra |
| `ASSOCIATED` | as classificadas em rubricas. **Com** `budgetId`, só as desse lote; **sem** ele, as de qualquer lote |
| `UNCLASSIFIED` | as que não estão em rubrica nenhuma |
| `SELECTED` | as de `invoiceIds` (lista separada por vírgulas). Vazia → `INVOICE_048`; mais de 300 → `INVOICE_049` |

> ⚠️ **O `UNCLASSIFIED` não é conveniência, é cobertura.** Uma fatura sem rubrica não pertence a lote
> nenhum, por isso sem esse âmbito os seus documentos não saíam em zip nenhum — e isso não é um caso
> de canto: na Vila Aleu, a 2026-10-02, **as 44 faturas estavam todas por classificar**, ou seja os 43
> documentos dela eram todos inalcançáveis por lote. `ASSOCIATED` (sem lote) e `UNCLASSIFIED` não se
> sobrepõem e, somados, dão o `ALL`. Desde a `V41` uma fatura por classificar **com lote** (`budget_id`)
> entra também no zip desse lote (`LOT`), sem rubrica — por isso essa fatura conta em `LOT` e em
> `UNCLASSIFIED`. Uma fatura classificada não se reparte entre lotes.

**`SELECTED` e segurança**: os ids vêm no query string, mas o ponto de partida do filtro é sempre
`findAllByEnterpriseIdForExport(enterpriseId)` — um id de outra obra posto à mão no URL não traz
nada, porque a interseção é com as faturas desta obra. O teto de **300** ids existe para o URL não
bater no limite do Tomcat e falhar com um erro que não diz nada; acima disso, `INVOICE_049`.

**Não confundir com `/construction-budget/enterprise/{id}/export/zip`**: esse é a **pasta da obra do
vault** — leva o livro `Despesas - <Obra>.xlsx` na raiz e os documentos em `Faturas/Lançadas/` (§7 de
[[excel-parity.md]]), para extrair em `Empreendimentos\<slug>\`. Este é um download de conveniência:
sem livro, sem pasta. O `_EM-FALTA.txt` que lista o que o Storage não devolveu existe nos dois, ao
lado dos documentos (na raiz aqui, em `Faturas/Lançadas/` lá).

`GET …/documents/summary?scope=&budgetId=` dá a contagem do âmbito sem tocar no Storage — é o que o
modal mostra antes de alguém pedir dezenas de MB. O `/documents/zip` **entra no rate limiting** dos
exports (é o mais pesado de todos); o `/documents/summary` fica de fora.

**Âmbito sem documentos** → `INVOICE_047`, e não um zip vazio. Até 2026-10-02 devolvia `200` com 22
bytes (um zip sem entradas): o browser "descarregava" e ninguém percebia que não havia nada. A
verificação é **antes** de o streaming começar — depois disso os cabeçalhos já seguiram e não há como
dizer porquê. O caso que o expôs: pedir o `LOT` de uma obra onde **nenhuma** fatura está classificada
(a Vila Aleu, com as 44 por classificar) — o lote de uma fatura vem da rubrica, por isso sem
classificação nenhum lote tem documentos. Quem chamar isto deve ler primeiro o `/documents/summary` e
explicar a causa ao utilizador, que é o que o `InvoiceDocumentsDownloadModal` faz.

## Pagamentos (`PaymentController`)

Fase 2 da paridade com o Excel. "Dar como pago" e "método de pagamento" são **um só gesto**,
e regista-se quem o fez. Um pagamento é uma entidade própria (`payment`) ligada às faturas
por uma junção (`invoice_payment`) — é o que faz o caso normal (1 fatura, 1 movimento) e o
caso raro (N faturas, 1 transferência) serem o **mesmo modelo**. Tudo `ADMIN`, `ACCOUNTANT`. Ver
[[database.md]] → `payment` e [[faturas-modelo-alvo.md]] §2.3.

| Método | Rota | Notas |
|---|---|---|
| POST | `/construction-invoices/{id}/payments` | multipart `payment` (JSON) + `proof` opcional. `paidOn`, `method`, `amount?` (por omissão o que falta liquidar), `reference?`, `notes?`. `201` → `PaymentResponseDTO` |
| POST | `/construction-invoices/payments` | agregado. `payment` JSON com `invoiceIds[]` + `amount` do movimento + `proof` opcional. `201` `AggregatePaymentResultDTO` com `created=true` se o valor bater com a soma; `200` `created=false` + `leftOut[]` se for **menor** |
| DELETE | `/construction-invoices/payments/{paymentId}` | anula: apaga as ligações e o movimento, as faturas voltam a `UNPAID`/`PARTIAL`. Fica em `activity_log`. `204`. Pagamento da folha de caixa → `CASH_011` (desassocia-se na folha) |
| POST | `/construction-invoices/payments/{paymentId}/notes` | sem corpo. Acrescenta às `notes` de cada fatura do movimento a frase das Observações do Excel (`Pago por … em …, X € junto com …`), com ` · ` entre o que já lá estava; repetir não duplica. O Excel não a repete, e anular o pagamento tira-a. O Backoffice pergunta depois de um pagamento de várias faturas. `200` |
| PUT | `/construction-invoices/payments/{paymentId}/proof` | multipart `proof` (PDF/JPEG/PNG, até 25 MB — `INVOICE_025`, `FILE_008` sem ficheiro): anexa ou **substitui** a prova. Devolve o pagamento. `200` |
| DELETE | `/construction-invoices/payments/{paymentId}/proof` | tira a prova; sem prova já, não faz nada. `200` |

**Estado de pagamento da fatura** sai em todos os DTOs de fatura, derivado (nunca coluna):
`paymentStatus` (`UNPAID` / `PARTIAL` / `PAID`), `paidAmount`, `netAmount` (= `totalAmount`
até à fase 3) e `payments[]` (cada movimento já do ponto de vista da fatura: quanto lhe
tocou, e "junto com" que outras faturas; `fromCashSheet = true` se nasceu de uma folha de caixa — a UI
mostra a etiqueta e não oferece "anular"). O selo de estado e o filtro `?outstanding=true` nas
listas vêm daqui.

| `method` | Valor do Excel `Metodo Pagamento` |
|---|---|
| `NUMERARIO` | `Numerário` |
| `MULTIBANCO` | `Pagamento MB`, `MB`, `TPA` |
| `TRANSFERENCIA` | `Transferência` |
| `OUTRO` | outro texto (o original vai para `notes`) |

Regras: uma fatura fora de `PROJECT` também pode ser paga (a quarentena e as despesas da
empresa têm pagamentos); o agregado **bloqueia** faturas de obras diferentes (`INVOICE_022`);
um valor abaixo do líquido numa fatura deixa-a `PARTIAL` (a única via de parcial na fase 2 —
não há repartição fina por linha); a prova de pagamento **não é obrigatória**.

**A prova depois do registo** (2026-10-07). Antes só se anexava no `POST`, e a volta era apagar e
recriar o pagamento — perdendo quem o registou e quando. O `PUT …/proof` anexa ou substitui; o
`DELETE …/proof` tira. Num **agregado** a prova é do movimento, por isso muda para todas as faturas que
ele cobre. O ficheiro antigo só sai do Storage **depois do commit** (apagá-lo antes deixava a linha a
apontar para nada num rollback), e o nome dele fica no `activity_log` (`EDIT` com
`{proof: attached|replaced|removed, previousFilename, filename}`).

## Recibos de fornecedor (`SupplierReceiptController`, `/supplier-receipts`)

Desde 2026-11-27 (`V56`). O recibo (`RC`/`RG` no QR) é um documento próprio ligado às N faturas
que liquida, que podem estar em várias obras. **Não muda o estado de pagamento**, que continua a
sair só dos `payments`. Tudo `ADMIN`, `ACCOUNTANT`, como os pagamentos. Desenho e porquês em
`notes/roadmap/recibos.md`. Schema em [[database.md]] → `supplier_receipt`.

| Método | Rota | Notas |
|---|---|---|
| POST | `/supplier-receipts/preview` | multipart `file` + `?linkedInvoiceIds=` opcional (as faturas já escolhidas). Lê o QR e **não grava nada**. `200` → `{qrRead, documentType, supplierNif, supplierName (do catálogo), receiptNumber, receiptDate, totalAmount, warnings[], candidateInvoices[]}`. `candidateInvoices` = faturas desse NIF (sem NC), em todas as obras: **por liquidar** (qualquer data, mais antigas primeiro) e depois as **pagas dos últimos 12 meses**, cada uma com `netAmount`, `paidAmount`, `remaining`, `paymentStatus`. Sem QR legível, o NIF vem das `linkedInvoiceIds`. Obras `is_test` só entram se uma das `linkedInvoiceIds` for de teste. Avisos: QR ilegível, tipo que não é `RC`/`RG` (um `FR` carrega-se como fatura), recibo já gravado com este nº, e os do próprio QR (anulado…) |
| POST | `/supplier-receipts` | multipart `receipt` (JSON `SupplierReceiptCreateDTO`) + `file` (PDF/JPG/PNG, até 25 MB, **obrigatório**). `invoiceLinks: [{invoiceId, amount}]` (≥1), `receiptNumber?`, `receiptDate`, `totalAmount`, `supplierName?`/`supplierNif?` (vazios herdam-se da 1.ª fatura que os tenha), `notes?`, `createPayment?: {method, paidOn? (omissão = data do recibo), reference?}`. `201` → `SupplierReceiptResponseDTO` (com `paymentIds[]` e `warnings[]`) |
| GET | `/supplier-receipts/{id}` | detalhe com URL assinada do ficheiro, `invoices[]` (nº, data, âmbito, obra, `amount`), `linkedSum`, `mismatch`, `paymentIds[]` |
| PUT | `/supplier-receipts/{id}` | JSON `SupplierReceiptUpdateDTO` (os mesmos campos): **substitui** as ligações inteiras. Não mexe no ficheiro nem nos pagamentos |
| PUT | `/supplier-receipts/{id}/file` | multipart `file`: substitui o ficheiro (o antigo sai do Storage depois do commit) |
| DELETE | `/supplier-receipts/{id}` | apaga o recibo, as ligações e o ficheiro. Os pagamentos que originou **ficam**. `204` |

Regras: ligações repetidas no pedido juntam-se (soma-se o valor); `mismatch = totalAmount −
Σ ligações` nunca é erro (descontos, retenções). **Um só fornecedor, só conflito real**: dois NIFs
diferentes bloqueiam; sem NIF de um dos lados compara-se o nome (trim, minúsculas, sem acentos);
quem não tem NIF nem nome passa; o NIF da própria Vilatro (`518849651`, lido por engano nalgumas
faturas importadas) não conta. Atravessar obras é aceite.

**"Registar também o pagamento"** (`createPayment`): paga, na **mesma transação**, as faturas ligadas
que ainda têm valor em falta, cada uma com `min(valor da ligação, em falta)`. **Um pagamento por obra**
(ou por âmbito, fora de obra), porque o agregado não atravessa obras (`INVOICE_022`). Cada pagamento sai
sem prova (o recibo é a prova) e com a nota `Pago pelo recibo <nº>`, e fica no `activity_log` como
`PAYMENT`. Sem nada por liquidar, o recibo grava na mesma, não cria pagamento e devolve um aviso. Uma
falha a pagar desfaz tudo, e o ficheiro sai do bucket. Por baixo está o `PaymentService.registerAllocated`
(alocações explícitas, erro em vez de `created=false`).

No **detalhe da fatura** (`GET /construction-invoices/{id}`) sai `receipts[]`: `{receiptId,
receiptNumber, receiptDate, totalAmount, amountForThisInvoice, fileUrl, fileFilename, alsoCovers:
[{invoiceId, invoiceNumber, enterpriseName}], mismatch}`. Nas listas vem vazio, como `transfers`.

| Código | HTTP | Quando |
|---|---|---|
| `RECEIPT_001` | 404 | recibo não encontrado |
| `RECEIPT_002` | 400 | faturas (ou o recibo) de fornecedores diferentes |
| `RECEIPT_003` | 400 / 409 | mesmo NIF + nº normalizado. 400 pelo serviço; 409 se dois pedidos em paralelo chegarem ao índice `uq_supplier_receipt_nif_number` |
| `RECEIPT_004` | 400 | sem faturas |
| `RECEIPT_005` | 400 | uma das faturas é nota de crédito |
| `INVOICE_001` | 404 | uma das faturas não existe |
| `FILE_008` / `FILE_003` / `FILE_002` | 400 / 400 / 413 | sem ficheiro / tipo não permitido / acima de 25 MB |

## Folhas de caixa (`CashSheetController`, `/cash-sheets`)

A folha de caixa do **gestor de obra** (perfil `SITE_MANAGER` sem conta, criado em `POST
/employees/site-managers`). **Tudo `ADMIN`** — package `cashsheet`, fora de `enterprises.controller`,
guardado pelo `CashSheetAccessTest`. Porquê de cada regra: [[../notes/roadmap/folha-de-caixa]].
Todas as escritas devolvem a folha inteira (`CashSheetDetailDTO`) e ficam no `activity_log` como
`CASH_SHEET` (a ação vai em `metadata.action`).

| Método | Rota | Descrição |
|---|---|---|
| GET | `/cash-sheets?managerId=&status=` | lista, mais recentes primeiro: `CashSheetSummaryDTO` = `{id, label ("PG 2026/03"), managerId, managerName, year, number, periodFrom, periodTo (mín/máx das despesas), openingBalance, totalTopUps, totalExpenses, balance, status, closedAt}` |
| POST | `/cash-sheets` | `{managerId}` → abre a próxima folha do gestor: nº = último do ano + 1 (recomeça a 1 em cada ano), `openingBalance` = `closingBalance` da última folha (0 se é a primeira). `201` |
| GET | `/cash-sheets/{id}` | `{summary, closingBalance, closedByName ("Verificou"), notes, first, last, lines[], topUps[]}`. Linha: `{id, spentOn, description, enterpriseId, enterpriseName (null = despesa da empresa), budgetId, budgetName (só se a obra tem mais de um lote vivo), amount, invoiceId, invoiceNumber, invoiceEnterpriseName, invoiceBudgetName, paymentId}` — com fatura, mostra-se e imprime-se a obra/lote **da fatura** (`invoice*`), não os escritos na linha — exceto o que a fatura não sabe: numa `UNIDENTIFIED` vem a obra da linha, e numa sem lote da mesma obra vem o lote da linha |
| PATCH | `/cash-sheets/{id}` | `{openingBalance?, notes?}`. O transporte só na **primeira** folha do gestor e com ela aberta (`CASH_014`) |
| POST | `/cash-sheets/{id}/close` | grava `closingBalance` = transporte + entradas − despesas, `closedAt` e `closedBy` |
| POST | `/cash-sheets/{id}/reopen` | só a **última** folha do gestor (`CASH_010`); apaga o saldo gravado |
| POST · PUT · DELETE | `/cash-sheets/{id}/lines` · `/cash-sheets/{id}/lines/{lineId}` | despesas: `{spentOn, description (≤500), enterpriseId?, budgetId?, amount > 0}`. Sem obra = despesa da empresa (sem lote). Obra com **um** lote vivo → a app escolhe-o; com **vários** → obrigatório (`CASH_013`); um lote apagado ou de outra obra → `BUDGET_015`. POST `201`. O POST aceita `invoiceId?`: a despesa nasce associada e a fatura paga, na mesma transação (mesmas regras do `PUT …/invoice`); o PUT ignora-o |
| GET | `/cash-sheets/recent-invoices` | as últimas 20 faturas **carregadas** (`createdAt` desc) que se podem associar a uma despesa nova: sem NC, sem pagamentos, não ligadas a outra despesa, líquido > 0. `{invoiceId, invoiceNumber, invoiceDate, supplierName, description, scope, enterpriseId, enterpriseName, budgetId, budgetName (só se o lote está vivo), netAmount}` |
| POST · DELETE | `/cash-sheets/{id}/top-ups` · `/cash-sheets/{id}/top-ups/{topUpId}` | entradas: `{receivedOn, method (NUMERARIO/MULTIBANCO/TRANSFERENCIA/OUTRO), amount > 0, bank?, reference?, notes?}`. POST `201` |
| GET | `/cash-sheets/{id}/lines/{lineId}/invoice-candidates` | faturas que podem pagar a despesa: **líquido = valor da despesa**, sem NC, sem nenhum pagamento, não ligadas a outra despesa, em qualquer obra ou âmbito (a fatura pode ainda não ter obra). As da obra da despesa primeiro, depois as mais recentes; máx. 50. `{invoiceId, invoiceNumber, invoiceDate, supplierName, enterpriseId, enterpriseName, budgetName, netAmount, sameEnterprise}` |
| PUT | `/cash-sheets/{id}/lines/{lineId}/invoice` | `{invoiceId}` → associa **e paga**: um pagamento `NUMERARIO` (via `PaymentService.registerAllocated`) com `paidOn` = data da despesa, `reference` `Folha de caixa PG 2026/03`, `notes` `Pago por <gestor>`; a fatura fica `PAID`. **Também com a folha fechada** (o saldo não muda) |
| DELETE | `/cash-sheets/{id}/lines/{lineId}/invoice` | desassocia: apaga esse pagamento, a fatura volta a por pagar. Também com a folha fechada; sem fatura, não faz nada |

Despesas e entradas só numa folha **aberta** (`CASH_003`). Apagar uma despesa com fatura desassocia-a primeiro (o pagamento sai); mudar o **valor** de uma despesa com fatura → `CASH_006` (desassocia-se antes). O pagamento criado pela folha não se anula no ecrã da fatura (`CASH_011`), e apagar a fatura apaga-o e deixa a despesa sem fatura.

| Código | HTTP | Quando |
|---|---|---|
| `CASH_001` | 400 / 409 | o gestor já tem uma folha aberta. 409 se dois pedidos em paralelo chegarem a `uq_cash_sheet_one_open` |
| `CASH_002` | 404 | folha não encontrada |
| `CASH_003` | 400 | folha fechada (despesas, entradas, transporte, ou fechar outra vez) |
| `CASH_004` / `CASH_012` | 404 | despesa / entrada não encontrada (ou de outra folha) |
| `CASH_005` | 400 | o perfil não é `SITE_MANAGER` (ou está eliminado) |
| `CASH_006` | 400 | líquido da fatura ≠ valor da despesa; ou mudar o valor de uma despesa com fatura |
| `CASH_007` | 400 | a fatura já tem pagamentos |
| `CASH_009` | 400 / 409 | a fatura já está ligada a outra despesa, ou a despesa já tem fatura. 409 se dois pedidos em paralelo chegarem a `uq_cash_sheet_line_invoice` |
| `CASH_010` | 400 | reabrir uma folha que não é a última do gestor (ou que já está aberta) |
| `CASH_011` | 400 | `DELETE /construction-invoices/payments/{id}` de um pagamento criado pela folha |
| `CASH_013` | 400 | obra com vários lotes, sem lote |
| `CASH_014` | 400 | transporte numa folha que não é a primeira |

## Notas de crédito

Fase 3 da paridade com o Excel. Uma NC só existe **agarrada a uma fatura já lançada** — o seu
único significado é "esta fatura vale menos X". Vive na mesma tabela
(`document_type = CREDIT_NOTE`, `related_invoice_id` = a origem). Tudo `ADMIN`. Ver
[[faturas-modelo-alvo.md]] §6 e [[database.md]] → `construction_invoice`.

- `GET /construction-invoices/{id}/credit-notes/split-preview?amount=100` → proposta de
  repartição negativa (`{ originAllocated, total, lines: [{budgetItemId, budgetItemCode,
  budgetItemName, amount<0}] }`), na proporção das despesas da fatura. Nada gravado. Origem
  sem despesa → `lines` vazio (a NC também não gera despesas).
- `POST /construction-invoices/{id}/credit-notes` → cria a NC. Corpo: `{ totalAmount (positivo),
  invoiceNumber?, invoiceAtcud?, invoiceDate?, supplierNif?, description?, notes?,
  documentStatus?, expenses?: [{budgetItemId, amount}] }`. A NC **herda** `scope`/obra da
  origem e o NIF por omissão (NIF diferente → grava com aviso). `expenses` são as linhas
  confirmadas (N desde a `V32`); o serviço grava-as sempre com `total_price` negativo. A soma
  das linhas **não** é imposta aqui — ao contrário do `split` de uma fatura: a NC corrige uma
  fatura que já pode estar torta, e prender quem a regista não ajudava.

**Líquido da fatura** = `totalAmount − Σ (totalAmount das suas NC)`, exposto em todos os DTOs
de fatura como `netAmount`, com `creditNoteTotal` e `creditNotes[]` (refs). É o `netAmount`
que os pagamentos cobrem e o filtro `?outstanding=` usa; as linhas `CREDIT_NOTE` nunca contam
como "por liquidar" nem entram no `pending-summary`. `POST .../{id}/payments` recusa uma NC
(`INVOICE_027`). O `preview` do upload passa a devolver `documentType` (campo `D` do QR): um
`"NC"` encaminha o utilizador para este fluxo em vez do registo normal.

## Classificar faturas em rubricas

Fase 4 da paridade com o Excel. Ver [[faturas-modelo-alvo.md]] §7 e
[[database.md]] → `construction_expense`.

**Repartir por N rubricas** — `POST /construction-invoices/{id}/expenses/split` (`ADMIN`).
Corpo `{ lines: [{budgetItemId, amount}] }`. **Substitui** a repartição atual por inteiro, nunca
acrescenta: editar uma repartição é redesenhá-la, e um "acrescenta esta linha" deixaria a soma a
divergir do total sem ninguém dar por isso. A soma **tem** de esgotar o `totalAmount`
(`INVOICE_028`); rubricas repetidas → `INVOICE_030`; lista vazia → `INVOICE_029`. Uma fatura
ainda **sem total** classifica-se na mesma e as linhas nascem a zero (§7). O
`PATCH .../allocate` continua a servir o caso normal de uma rubrica.

**A fatura na resposta** ganhou:

| Campo | O que diz |
|---|---|
| `allocations[]` | `{expenseId, budgetItemId, budgetItemCode, budgetItemName, amount, chapter}` — a verdade completa. `chapter` é a mesma regra do ecrã "Classificar": a rubrica ainda tem filhas `ITEM` |
| `allocationStatus` | `NONE` · `COMPLETE` · `PARTIAL` · `PROVISIONAL` (fatura sem total, linhas a zero) |
| `unallocatedAmount` | `total − Σ despesas`; null quando a fatura não tem total |
| `expenseId`, `budgetItemId`, `budgetItemCode`, `budgetItemName` | **só preenchidos com exatamente uma** afetação; null quando repartida — apontar para a primeira mentiria sobre as outras |
| `allocated` | continua a ser "tem ≥1 despesa" (semântica inalterada) |

**Sugestão com o porquê** — `GET /construction-invoices/{id}/rubric-suggestion` (`ADMIN` ou
`EMPLOYEE`) → `{ budgetItemId, code, name, source, explanation, referenceEnterprise }`, ou `204`.
Dois níveis, o primeiro que existir ganha:

1. `HISTORY_PROJECT` — a rubrica onde as faturas deste NIF **costumam** ser lançadas nesta obra.
   É "a mais usada", não "a última", de propósito: uma classificação errada isolada não passa a
   mandar na sugestão. `explanation`: "4 das 5 faturas de Casa Dolores nesta obra foram para 5.1.2."
2. `HISTORY_GLOBAL` — sem histórico aqui, procura noutras obras e atravessa pelo **código**
   (`4.2.1` é o mesmo em orçamentos do mesmo empreiteiro). Só vale se esta obra tiver esse código.

Não há nível de **regras** declaradas (`supplier_rubric_rule`): ficaram de fora por decisão de
2026-09-08 — o histórico já cobre os casos que interessam, as regras envelhecem, e no vault da
Vilatro nunca existiram. A sugestão **nunca grava sozinha**. O nome do fornecedor na `explanation` — e o
`supplierName` de qualquer resposta de fatura — cai para o **catálogo** (`supplier` por NIF) quando a
fatura não o tem (2026-09-17): só leitura, não grava nada na fatura; antes aparecia o NIF cru mesmo
com a empresa registada ao lado.

**Lote** — `POST /construction-invoices/batch-allocate` (`ADMIN`), corpo
`{ invoiceIds: [], budgetItemId }` → `{ succeeded, failures: [{invoiceId, invoiceNumber,
errorCode, message}] }`. **Melhor esforço**, à imagem do upload que já é por-ficheiro: uma
fatura que outro separador entretanto classificou não faz perder as outras quatro.

**Procurar rubrica** — `GET /construction-budget/enterprise/{enterpriseId}/search?q=&limit=20`
(`ADMIN` ou `EMPLOYEE`) → `[{budgetId, budgetName, id, code, name, path, depth, chapter, rolledUpBudget, spentTotal,
remaining, overBudget}]`. Aceita código (`4.2`) ou texto (`betão`); o `path` completo
(`4. Estrutura › 4.2 Lajes › 4.2.1 Betão`) é o que distingue os três "Betão" de um orçamento
real. Rubricas que não aceitam despesas não aparecem; `chapter: true` assinala que ainda tem
sub-rubricas por baixo — classificar ao capítulo é legítimo, mas fica assinalado. **`q` vazio ou
omitido devolve os capítulos** (2026-09-17) — é o estado inicial do campo de pesquisa do ecrã
"Classificar", que antes ficava em branco até se escrever alguma coisa. **Um `q` só de dígitos e
pontos é pesquisa por código: prefixo no mesmo nível** (2026-09-21) — `2` dá a `2` e a `20` (não a
`2.1`, a `20.1` nem a `12`), `2.` dá as filhas diretas da `2`, `2.1` dá a `2.1` e a `2.10`; é o que
"ver sub-rubricas ›" assume ao escrever `2.`. Antes era `contains` e `2` trazia a árvore inteira.
Texto continua a procurar em toda a árvore (`BudgetItemSearchTest`). Procura em **todos os lotes** da vila; com mais do que um, o `path` começa pelo nome do lote (`Lote A › 4. Estrutura › …`), porque o `4.2.1` existe em todos (`BudgetLotsTest`).

## Transferir faturas (`ConstructionInvoiceController`)

Fase 5 da paridade com o Excel. Mudar uma fatura de obra ou de âmbito é uma **transferência com
razão obrigatória**, nunca edição direta do `scope`/`enterprise` (o `PUT /{id}` não lhes toca).
Ver [[faturas-modelo-alvo.md]] §4.

`POST /construction-invoices/{id}/transfer` (`ADMIN`), corpo
`{ targetScope, targetEnterpriseId?, reason, targetBudgetId?, keepRubrics? }`:

- `targetScope` `PROJECT` exige `targetEnterpriseId`; `COMPANY`/`UNIDENTIFIED` **não** o aceitam e
  a obra é limpa (check `ck_invoice_scope_enterprise`).
- `targetBudgetId` é o lote de destino, só com `PROJECT` (tem de ser um lote vivo da obra de destino,
  senão `BUDGET_LOT_NOT_FOUND`). Sem ele, numa obra de um só lote esse lote é deduzido.
- **Mudança de lote** (desde 2026-11-15): com a obra atual e outro `targetBudgetId`, a fatura e as NC
  ligadas mudam de lote sem sair da obra. A repartição antiga e os nomes dos lotes ficam no log. Com
  `keepRubrics: true`, cada despesa passa para a rubrica com o **mesmo código** no lote de destino e
  mantém o valor. É tudo ou nada: basta faltar uma para recusar com `INVOICE_053`. Sem
  `keepRubrics`, as despesas são apagadas. Aqui `suggestIncident` é sempre `false`.
  `GET /construction-invoices/{id}/lot-move-preview?targetBudgetId=` (`ADMIN`/`ACCOUNTANT`, só
  leitura) devolve `{ canKeep, lines[] }`, com a correspondência de cada despesa, para o modal decidir
  se pergunta.
- `reason` obrigatória (`@NotBlank` → `VALIDATION_ERROR`).
- **Apaga as despesas** da fatura — sem obra não há rubrica a que pertençam — depois de guardar a
  repartição antiga (a da fatura **e a de cada nota de crédito ligada**) no `activity_log`
  (`activity_type = transfer`, snapshot em `metadata`). A escrita do log é **síncrona**, na mesma
  transação: se a transferência falhar a seguir, o log desaparece no rollback.
- As **notas de crédito** (`related_invoice_id`) seguem a fatura: mesmo âmbito, mesma obra,
  despesas apagadas.
- **Documentos e pagamentos ficam** — presos pela FK `invoice_id`, nada a mover. Um pagamento
  agregado que passe a atravessar obras é aceite: o invariante "mesma obra" do `registerAggregate`
  só vale à criação, e as somas por obra usam o valor por fatura (`invoice_payment.amount`).
- Recusa: destino = obra `is_test` (`INVOICE_031`); destino = âmbito/obra atual (`INVOICE_032`);
  chamada sobre uma NC (`INVOICE_033`).

Resposta: `{ invoice, suggestIncident }` — `suggestIncident` fica `true` quando a fatura trazia
repartição, pagamentos ou NC (os casos em que vale a pena propor registar uma inconsistência).

**Em "Por identificar", preencher a obra É transferir** — o Backoffice abre o mesmo fluxo com
`targetScope` fixo em `PROJECT`.

**"Outra rubrica desta obra" no drawer de transferir NÃO é uma transferência** (desde 2026-09-21): o
`TransferInvoiceDrawer` mostra esse quarto destino só numa fatura de obra, e ao confirmar chama
`POST /{id}/expenses/split` com **uma linha** (`amount = totalAmount`) — substitui a repartição inteira e
serve a fatura já associada (o `allocate` recusava com `INVOICE_004`) e a que ainda não está. Não pede
razão, não escreve no `activity_log`, não gera `suggestIncident` e **não toca nas NC ligadas** (ficam com
a repartição delas — só a transferência de obra as arrasta). A rubrica escolhe-se com o
`RubricSearchField` do ecrã de classificação.

O **detalhe da fatura** (`GET /construction-invoices/{id}`) ganhou `transfers[]`:
`{ transferredAt, fromScope, fromEnterpriseId, fromEnterpriseName, toScope, toEnterpriseId,
toEnterpriseName, reason, byName }`, da mais recente para a mais antiga. É uma projeção leve das
entradas `transfer` do `activity_log` — **só vem no detalhe**, nas listas vem vazio.

## Importar a folha "Despesas" do Excel (fase 6)

`POST /construction-invoices/import-excel` — o sentido Excel → app do contrato de
[[excel-parity.md]] §9; o inverso é `GET /construction-budget/enterprise/{id}/export`.
Serviço: `DespesasExcelImportService`. Só `ADMIN`.

| Parâmetro | Notas |
|---|---|
| `scope` | `PROJECT` (exige `enterpriseId`), `COMPANY` ou `UNIDENTIFIED` (proíbem-no). Em `UNIDENTIFIED` lê o `Faturas por identificar.xlsx` — ver abaixo |
| `file` | multipart, o `Despesas - <Obra>.xlsx` (ou `Despesas da empresa.xlsx`; na quarentena o `Faturas por identificar.xlsx`). Lê **só a folha `Despesas`** (`Por identificar` na quarentena), pelo nome; as colunas pelo cabeçalho normalizado (`\s+`→espaço, sem acentos, sem caixa — o "Metodo\nPagamento" real passa), nunca pela letra. `Rubrica`, `Fornecedor` e `NIF` são opcionais |
| `dryRun` | `true` por omissão: devolve o relatório, nada gravado. `false` grava tudo numa transação |
| `answers` | parte multipart JSON `{ answers: [{ questionId, value }] }` — as respostas às `questions` do `dryRun` |

**O que a leitura faz** (detalhe e decisões em [[excel-parity.md]] §9): agrupa as linhas por
`Nº Fatura` (as sem nº só quando contíguas e iguais em tudo menos rubrica/valor); `Imprimir`/`Pedir`
→ `documentStatus`; `-` conta como sem nº; linha negativa = nota de crédito; `Liquidada` (`x`/`X`/`Sim`)
+ `Metodo Pagamento` (mapa §4, sem acentos/caixa) + `Observações` ("Pago por … em dd-mm-aaaa (ref)",
"Pago parcialmente …", "… junto com …", "Nota de crédito da fatura …" — as frases que o exportador
gera são lidas de volta; o resto fica em `notes`); `Rubrica` `<Art> — …` → `construction_expense`
por linha (inexistente ou título = erro); `Bizdocs` → `sentToAccountant`; a linha
"Despesa registada à mão na app, sem fatura." volta a ser uma despesa solta.

**Resposta** `ExpensesImportResultDTO`: `{ dryRun, scope, sheetName, rowCount, invoiceCount,
creditNoteCount, manualExpenseCount, transferredCount, paidCount, partiallyPaidCount, unpaidCount, parsedTotal,
sheetTotal, totalDifference, errors[{excelRow, message}], warnings[], questions[], invoices[] }`.
`invoices[]` é a pré-visualização (uma por fatura, com `key`, `excelRows`, `lines[{excelRow,
rubricCode, rubricLabel, amount}]`, `paymentStatus`, `creditNoteOrigin`, `duplicate`, `possibleEnterprises`,
`askWhom`, `transferTo`, …).

**Bloqueia a gravação** (`errors`, → `INVOICE_043`): rubrica inexistente/título, nº que já existe
na app (comparado sem NIF, decisão 18 do Vilatro; obras `is_test` não contam), data ilegível, fatura liquidada
sem data nem "Pago … em", e **a soma das linhas ≠ linha TOTAL da `TabelaDespesas`** acima de 1
cêntimo — ao contrário do orçamento, aqui a diferença é erro (passo 9 do §9).

**Pergunta** (`questions`, → `INVOICE_044` se por responder): `CREDIT_NOTE_ORIGIN` (opções
`file:<key>` para uma fatura do ficheiro, `db:<uuid>` para uma já na app, `SKIP`) e
`AGGREGATE_PAYMENT` (faturas pagas com a mesma observação com data — `ONE_PAYMENT` ou `SEPARATE`).
Os `id` das perguntas derivam da linha do Excel, por isso são estáveis entre o `dryRun` e a gravação.

**Gravação**: `register` → `split` (rubricas) → NC (`createCreditNote`, com as despesas negativas
da linha) → pagamentos (`registerAggregate` / `markAsPaid`; uma fatura anulada por inteiro por NC do
ficheiro entra **sem** pagamento, com aviso — líquido zero). Uma linha sem valor entra com total nulo
(por rever), com aviso. No fim confere contra a folha: nº de
faturas, Σ e nº de liquidadas — diferença → `INVOICE_046` e rollback. Uma obra `is_test` só aceita
um ficheiro `TESTE - …` (o que o exportador gera para obras de teste) → senão `INVOICE_045`.
Os documentos de `Faturas\Lançadas\` **não** entram por aqui — juntam-se depois por `POST /{id}/documents`,
um a um (a migração de 2026-09-18 fê-lo com a correspondência pelo nº no nome do ficheiro; regras em
[[excel-parity.md]] §9, passo 7).

**Quarentena** (`scope=UNIDENTIFIED`, desde 2026-09-20): o mesmo endpoint lê a folha
`Por identificar` (tabela `TabelaPorIdentificar`) do `Faturas por identificar.xlsx` — as 8 colunas
da `Despesas` (sem `Rubrica`: rubrica aqui é erro) mais quatro, todas opcionais:
`Fornecedor` → `supplierName`, `Obras possíveis` → `possibleEnterprises`, `Perguntar a` → `askWhom`,
`Aqui desde` → acrescentado a `notes` como "Em quarentena desde dd-mm-aaaa." (não há coluna própria;
`created_at` é a data da importação). `Empreendimento` é o valor da dropdown do vault: o **slug** de
uma obra (= nome da pasta) ou `Despesas da empresa`. Preenchido, a fatura entra em `UNIDENTIFIED` e é
**transferida na mesma transação** (`ConstructionInvoiceService.transfer`, razão automática que cita
a folha e a célula → `activity_log` como qualquer transferência) para essa obra ou para `COMPANY`,
antes das NC e dos pagamentos. Slug sem obra na app, ou obra `is_test` → erro por linha (→ `INVOICE_043`
na gravação); a obra cria-se primeiro, com o nome da pasta. O relatório traz `transferredCount` e, por
fatura, `transferTo` (nome da obra ou "Despesas da empresa"). Os PDFs de `Faturas por identificar\Lançadas\`
juntam-se depois, como nas obras.

## Inconsistências (`InvoiceIncidentController`, `/invoice-incidents`)

Fase 5. Notas livres (markdown) sobre uma ou mais faturas que ficaram por conciliar —
tipicamente depois de uma transferência. A transferência **sugere** criar uma (`suggestIncident`);
a criação é sempre à mão. Tudo `ADMIN`. Ver [[database.md]] → `invoice_incident`.

| Método | Rota | Notas |
|---|---|---|
| GET | `/invoice-incidents` | lista; por resolver primeiro, depois as mais recentes |
| GET | `/invoice-incidents/{id}` | uma; `INVOICE_034` se não existir |
| POST | `/invoice-incidents` | `{ title, body, invoiceIds[] }` — `body` markdown, `invoiceIds` não vazio; `201`. Fatura inexistente → `INVOICE_035` |
| POST | `/invoice-incidents/{id}/resolve` | marca `resolvedAt`/`resolvedBy`; idempotente (não mexe na data se já resolvida) |

`InvoiceIncidentResponseDTO`: `{ id, title, body, resolvedAt, resolvedBy, resolvedByName,
createdBy, createdByName, createdAt, updatedAt, invoices: [{id, invoiceNumber, supplierName,
scope, enterpriseId}] }`.

### Ordem das listas de faturas

Decidido a 2026-11-13: **as listas de faturas abrem pela data da fatura, da mais recente para a mais
antiga**. As faturas sem data ficam no fim e o desempate é pela data de upload (`createdAt`), também a
mais recente primeiro. Vale para a obra (`/enterprise/{id}`), a empresa (`/company`) e a quarentena
(`/unidentified`, que até então vinha da mais antiga para a mais recente) por omissão do `@SortDefault`, e para as
queries fixas (pesquisa global, notas de crédito), que já faziam `invoice_date desc nulls last, created_at desc`.

- Um `sort=` explícito continua a mandar (o clique nas colunas "Data" e "Carregada em" do `InvoicesList`).
  Sempre que o `sort` inclui `invoiceDate`, `ConstructionInvoiceService.undatedLast` acrescenta-lhe
  `nulls last` nos dois sentidos, porque num `desc` o Postgres põe os `NULL` à frente (`InvoiceListOrderTest`).
- **Exceção, de propósito**: "A pagar" (`/outstanding`) continua por urgência de vencimento — ver abaixo.
- A exportação para o Excel e os backups seguem a ordem do vault (ascendente), que não mudou.

### Pesquisa global de faturas

`GET /construction-invoices/search?q=&size=` (2026-10-22) responde a "onde está aquela fatura?" sem
saber em que obra ela está, ou se está na empresa ou na quarentena. Devolve uma **lista** (não um `Page`) de
`InvoiceSearchResultDTO`, uma linha leve sem repartições, pagamentos nem miniaturas: `id, documentType,
scope, enterpriseId, enterpriseName, budgetName, invoiceNumber, supplierName, supplierNif, invoiceDate,
totalAmount, paymentStatus`. `budgetName` é o lote da fatura **só quando a obra tem mais de um lote vivo** (senão `null`, e o modal mostra só a obra). O detalhe vem do `GET /{id}` quando se clica.

**Filtros** (2026-11-10), todos opcionais e combináveis (`GlobalInvoiceSearchFilter`):

| Parâmetro | Filtra |
|---|---|
| `enterpriseId` | só as faturas desta obra |
| `scope` | `COMPANY` ou `UNIDENTIFIED` — é o "Despesas da empresa" / "Por identificar" do select de obra do modal, que é um só select com `enterpriseId` |
| `supplierNif` | NIF exato |
| `paymentStatus` | `PAID`, `PARTIAL`, `UNPAID`, ou `OUTSTANDING` (= por pagar + parcial). Com ele ativo **as notas de crédito saem**, como no `search` por obra, e o JPQL é o mesmo (pagamentos + NC ≥ total = paga) |

**Com pelo menos um filtro, o `q` deixa de ser obrigatório**: a lista sai só dos filtros. O modal pede então
`size=50` e, com 50 resultados, avisa "A mostrar as 50 mais recentes". Um valor de `scope` que não converte dá
`400`, não `500` (`GlobalExceptionHandler`, `MethodArgumentTypeMismatchException`).

- **Texto**: `lower() like` (distingue acentos, como as outras listas) sobre fornecedor, NIF, número,
  ATCUD, descrição, notas, nome do ficheiro e as linhas da classificação (nome, descrição e observações
  de cada `construction_expense`). Desde 2026-11-17 é **o mesmo conjunto** no `q` por obra e no da
  empresa e da quarentena — antes a obra não tinha a descrição nem o valor, e a empresa/quarentena não tinha o ficheiro.
- **Valor exato**: se o `q` se lê como valor (`1 234,56 €`, `1.234,56`, `1234,56`, `1234.56`), também
  casa `total_amount =` esse valor (`ConstructionInvoiceService.parseSearchAmount`).
- **Mínimo de 2 caracteres**, sem filtros: abaixo disso devolve `[]` sem consultar a BD. `size` vai de 1 a 50 (20 por omissão).
- Ordem: `invoice_date desc nulls last`, depois `created_at desc`.

### A pagar: por liquidar em todas as obras

`GET /construction-invoices/outstanding` é a única lista paginada de faturas que atravessa obras (a
pesquisa global também as atravessa, mas é uma lista curta, sem paginação). Devolve
`OutstandingByUrgencyDTO`, não um `Page`:

| Campo | O que é |
|---|---|
| `invoices` | a página pedida (`ConstructionInvoiceResponseDTO`), **já ordenada** |
| `enterpriseNames` | `{ enterpriseId: nome }` das obras que aparecem na página; uma despesa da empresa tem `enterpriseId` nulo e não entra |
| `page`, `size`, `totalElements` | paginação (`size` 1–100, por omissão 20) |
| `total` | Σ (líquido − pago) de **toda** a lista filtrada |
| `overdueCount`, `overdueTotal` | as que já passaram o vencimento (vencer hoje ainda não é estar vencida), dentro do filtrado |
| `withoutDueDateCount` | as que não têm vencimento, dentro do filtrado |
| `suppliers` | `[{nif, name}]` — as opções do select de fornecedor: quem tem faturas por liquidar **dentro dos outros filtros**, calculado antes de filtrar por fornecedor (escolher um não esvazia a própria lista) |

**Filtros** (2026-11-10, `OutstandingFilter`), todos opcionais; aplicam-se em memória **depois** de ordenar
por urgência e **antes** dos totais e da paginação — os totais do topo são do filtrado e a ordem mantém-se:

| Parâmetro | Filtra |
|---|---|
| `enterpriseId` | só esta obra |
| `company=true` | só as despesas da empresa. Com `enterpriseId` ao mesmo tempo → `400` |
| `supplierNif` | NIF exato |
| `dueBucket` | `OVERDUE` (antes de hoje) · `WEEK` (hoje..hoje+7) · `MONTH` (hoje..hoje+30, **inclui** a semana) · `NONE` (sem vencimento). As faixas não incluem as vencidas. Valor inválido → `400` |
| `approvedForPayment` | `true` só as aprovadas, `false` só as por aprovar |
| `sentToAccountant` | `true` só as enviadas, `false` só as por enviar |

**Pesquisa avançada** (2026-11-13 — o modal "Filtros" da lista da obra, `variant="outstanding"`), com a
semântica dos filtros da caixa de entrada (ver "Filtros da caixa de entrada"), mas em memória
(`applyAdvancedOutstandingFilter`). Pagamentos, repartições e documentos só se carregam quando o filtro
que os usa está ligado:

| Parâmetro | Filtra |
|---|---|
| `q` | fornecedor, NIF, nº, ATCUD, notas ou nome do ficheiro (contém, sem maiúsculas) |
| `documentStatus` | `ARCHIVED` · `MISSING` · `TO_PRINT` · `TO_REQUEST` |
| `paymentStatus` | `UNPAID` (nada pago) · `PARTIAL` (algum pago, com total). `PAID` nunca casa: tudo aqui está por liquidar |
| `allocationStatus` | `NONE` · `PROVISIONAL` · `PARTIAL` · `COMPLETE`, a mesma regra do `allocationStatus` da resposta |
| `from`, `to` | data da fatura, inclusive; as sem data saem |
| `minAmount`, `maxAmount` | total, inclusive; as sem total saem |
| `budgetItemId` | rubrica **e sub-árvore**. Só com `enterpriseId`: sem a obra → `400` |

O `findOutstandingExcludingScope` não mudou de assinatura. Na página,
os filtros são só estado local (nem URL, nem `localStorage`).

- **O que entra**: a mesma definição de "por liquidar" do filtro `outstanding=true` (pago + notas de
  crédito < total, ou ainda sem total), em `PROJECT` e `COMPANY`. **Ficam de fora** a quarentena
  (`UNIDENTIFIED` — não se paga o que ainda não se sabe de quem é), as notas de crédito, as obras
  `is_test` e as eliminadas. Obras concluídas ou arquivadas **entram**: uma dívida não desaparece por
  a obra ter acabado.
- **A ordem** é fixa e não há `sort`: vencimento ascendente (logo, vencidas primeiro), sem vencimento
  no fim; desempate pela data da fatura, a mais antiga primeiro.
- **Ordena e pagina em memória.** O vencimento é derivado (ver [[#Vencimento da fatura]]) e não há
  coluna por onde a base de dados o ordene. Carrega todas as faturas por liquidar e o catálogo de
  fornecedores de uma vez; só a página pedida passa pelo `toResponseDTO`. Serve para dezenas ou
  poucas centenas de faturas — se um dia forem milhares, é aqui que se sente.
- **Pagar várias a partir daqui** continua a obedecer a `INVOICE_PAYMENT_CROSS_ENTERPRISE`: um
  pagamento agregado é de uma obra só. O cliente desativa o botão quando a seleção mistura obras.

**Lista de pagamentos** (2026-11-24): `GET /construction-invoices/outstanding/payment-list?format=XLSX|PDF`
(`ADMIN`, `ACCOUNTANT`), com os mesmos filtros de `/outstanding` menos `page`/`size` — e o
`approvedForPayment` **forçado a `true`**: só entram as aprovadas para pagamento e ainda por liquidar.
Devolve o ficheiro (`Pagamentos aprovados - AAAA-MM-DD.xlsx|.pdf`), **agrupado por fornecedor**: nome, NIF,
os IBAN da ficha com o banco de cada um (`Iban.bankOf`, o mesmo mapa de códigos PT do Backoffice), e por baixo
as faturas (nº, data, vencimento, obra, **a pagar** = líquido − pago) com o total do fornecedor e o total geral.
Fornecedores por ordem alfabética, "por identificar" no fim; faturas pela ordem de urgência. Sem nenhuma →
`400`/`INVOICE_054`, para não descarregar um ficheiro vazio. O PDF usa as fontes base (WinAnsi): um carácter
fora dele sai como `?`. `PaymentListExportService`; botão "Exportar" em "A pagar" (com os filtros do ecrã) e no
cartão "Aprovadas para pagamento" da página inicial (sem filtros).

Ao lado, no mesmo cartão, **"Marcar como pagas"** (2026-11-25), com confirmação: liquida **todas** as
aprovadas por liquidar, e não só as 5 que o cartão mostra. Não há rota em bloco: o Backoffice percorre o
`/outstanding?approvedForPayment=true` em páginas de 100 e faz um `POST /{id}/payments` por fatura (hoje,
`TRANSFERENCIA`, `amount: null` = o que falta). Fica um pagamento por fatura, como no "Marcar como paga" do
menu de contexto, e anula-se fatura a fatura. Não é atómico: as que falham são nomeadas e as outras ficam
pagas. As sem total ficam de fora, porque o backend as recusaria.

### Vencimento da fatura

Três campos em `ConstructionInvoiceResponseDTO`, em todas as listas e no detalhe:

| Campo | O que é |
|---|---|
| `dueDate` | o vencimento que vale: o manual se houver, senão `invoiceDate + paymentTermDays` do fornecedor com o mesmo NIF. **Derivado, nunca coluna.** `null` = sem vencimento |
| `dueDateOverride` | o vencimento escrito à mão (`construction_invoice.due_date_override`), ou `null`. Edita-se por `PATCH /{id}/due-date`, **não** pelo `PUT` — para corrigir outro campo nunca o apagar por omissão |
| `dueDateBasis` | de onde vem o `dueDate`, ou porque falta (tabela abaixo) |

| `dueDateBasis` | `dueDate` | Quando |
|---|---|---|
| `MANUAL` | preenchido | a fatura tem vencimento manual |
| `SUPPLIER_TERM` | preenchido | data da fatura + prazo do fornecedor |
| `NOT_APPLICABLE` | `null` | nota de crédito — não se paga, não vence |
| `NO_SUPPLIER_NIF` | `null` | a fatura não tem NIF (todas as importadas do Excel) |
| `SUPPLIER_NOT_IN_CATALOG` | `null` | o NIF não está no catálogo |
| `NO_PAYMENT_TERM` | `null` | o fornecedor existe mas não tem prazo |
| `NO_INVOICE_DATE` | `null` | há prazo, mas a fatura não tem data de onde o contar |

Não há prazo global por omissão: sem prazo no fornecedor e sem vencimento manual, a fatura não
vence. O vencimento não depende do estado de pagamento — uma fatura paga continua a tê-lo; é o
cliente que deixa de a mostrar como "vencida". A regra vive em `InvoiceDueDate.of`.

### Aprovação para pagamento

O passo entre "lançada" e "paga" (`V46`). Quatro campos em `ConstructionInvoiceResponseDTO`:
`approvedForPayment`, `approvedForPaymentBy`, `approvedForPaymentByName`, `approvedForPaymentAt`.

- **Não bloqueia o pagamento.** `POST …/payments` aceita uma fatura não aprovada exatamente como
  antes; o aviso é só do cliente (confirmação do "Marcar como pago", `MarkPaidDrawer`,
  `AggregatePaymentDrawer`). É o que mantém válidos, sem aprovação retroativa, as faturas já pagas
  e os pagamentos do import do Excel, do email e do extrato — `PaymentService` não sabe que a
  aprovação existe.
- **Aprovar** recusa uma nota de crédito (`INVOICE_027`) e uma fatura já liquidada (`INVOICE_019`);
  uma parcialmente paga aprova-se. Aprovar outra vez não muda quem aprovou primeiro nem quando.
- **Retirar** é sempre possível, mesmo depois de paga, e limpa quem e quando. Não desfaz pagamento
  nenhum.
- Aprova qualquer `ADMIN`. Quando existir o role "contabilidade" também há de poder — é só o
  `@PreAuthorize` deste endpoint.
- Não há endpoint de lote: o "Aprovar N" da página de obra chama este uma vez por fatura.
- Editar ou transferir a fatura depois de aprovada **não** retira a aprovação.

## Fornecedores (`SupplierController`, `/suppliers`)

Catálogo **NIF → nome da empresa**. Existe porque o QR da AT identifica o emitente só pelo NIF
(campo `A`) — **não há campo para o nome** na especificação. Sem catálogo, o nome era escrito à
mão uma vez por fatura, para sempre.

É **global, não por projeto**: o mesmo NIF é a mesma empresa em todas as obras. A ligação às
faturas faz-se pelo NIF e não por chave estrangeira, para uma fatura poder existir com um
fornecedor que ainda não está no catálogo — que é o estado normal de uma fatura acabada de
carregar.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/suppliers?q=` | `ADMIN` ou `EMPLOYEE` — catálogo por ordem alfabética, com `invoiceCount` |
| GET | `/suppliers/unknown-nifs` | `ADMIN` ou `EMPLOYEE` — NIFs vistos nas faturas ainda sem empresa, do mais frequente para o menos |
| POST | `/suppliers` | `ADMIN` — dá nome a um NIF (e, se vier, o prazo); devolve `201` |
| PUT | `/suppliers/{id}` | `ADMIN` — renomeia e/ou muda o prazo e os IBAN. **Substitui tudo**: `notes` e `paymentTermDays` omitidos ficam a `null`, `ibans` a `[]` |
| DELETE | `/suppliers/{id}` | `ADMIN` — tira do catálogo; devolve `204` |

**Gravar propaga-se às faturas.** `POST` e `PUT` escrevem o nome nas faturas desse NIF que
estejam **sem nome** — de todos os projetos — e devolvem quantas foram (`invoicesUpdated`). Só
as vazias: um nome escrito à mão é uma correção deliberada de quem tinha o papel à frente, e o
catálogo não tem autoridade para a deitar fora. No sentido inverso, o `upload`/`preview` de uma
fatura nova consulta o catálogo e nasce já com o nome (`applyKnownSupplierName`).

`DELETE` **não** limpa o nome das faturas: o nome já lá está escrito e é um dado do documento,
não uma referência viva à tabela. Apagar só significa "deixa de preencher sozinho a partir de
agora".

**Prazo de pagamento** (`paymentTermDays`, desde a `V45`): dias a contar da data da fatura, `0`–`365`.
`null` é "sem prazo" e `0` é pronto pagamento — não são o mesmo. É dele que sai o vencimento de
cada fatura desse NIF (ver [[#Vencimento da fatura]]); mudar o prazo muda o vencimento de **todas**
as faturas do fornecedor, antigas incluídas, porque o vencimento nunca é gravado. Apagar o
fornecedor, ou mudar-lhe o NIF, deixa essas faturas sem vencimento.

`unknown-nifs` traz `suggestedName` — um nome que alguém já escreveu à mão nalguma fatura desse
NIF, se existir — para o ecrã o mostrar pré-preenchido em vez de o pedir outra vez.

**IBAN** (`ibans`, lista, desde a `V54`; a `V53` tinha um só): **um por banco**, para pagar por
transferência — a app só os mostra e copia, a transferência faz-se no homebanking. O `POST`/`PUT`
aceitam cada um com espaços ou hífenes (como vem impresso); o service normaliza (sem espaços,
maiúsculas), valida formato + mod-97 (`util/Iban.java`, espelhado em `utils/iban.ts` no Backoffice),
tira vazios e repetidos e mantém a ordem; um inválido recusa a gravação toda com `SUPPLIER_003`. Máx. 10.
Lista vazia ou omitida apaga-os (o `PUT` substitui tudo). A resposta de cada fatura traz `supplierIbans` —
os da ficha com o mesmo NIF, resolvidos na leitura como o vencimento; `[]` sem ficha ou sem IBAN. O nome
do banco **não** vem da API: o Backoffice lê-o dos dígitos 5-8 de um IBAN PT (`bankOfIban`, só códigos
conhecidos; os outros mostram "IBAN").

Códigos de erro: `SUPPLIER_001` (não encontrado), `SUPPLIER_002` (NIF já no catálogo), `SUPPLIER_003` (IBAN inválido).

## Tarefas (`TaskController`, `/tasks`)

Tarefas isoladas no seu próprio schema `tasks`, atribuíveis a um ou mais utilizadores `worksite.profile`. **Não estão ligadas a nenhum imóvel/ativo** — esse conceito não existe no Worksite.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/tasks` | `ADMIN` ou `EMPLOYEE` (empregado só vê as tarefas onde está atribuído) |
| GET | `/tasks/{id}` | `ADMIN` ou `EMPLOYEE` |
| POST | `/tasks` | `ADMIN` |
| PUT | `/tasks/{id}` | `ADMIN` ou utilizador atribuído (validado no service) |
| PATCH | `/tasks/{id}/status` | `ADMIN` ou utilizador atribuído (validado no service) |
| DELETE | `/tasks/{id}` | `ADMIN` |

## Horários de trabalho (`WorkScheduleController`, `/attendance/work-schedules`)

Catálogo de horários do módulo de assiduidade (`V42`, schema `attendance`). Um horário é **atribuível**:
cria-se uma vez e dá-se a quem se quiser, porque cada trabalhador pode ter o seu. Tudo `ADMIN` — o
self-service do funcionário é a fase 5 de [[../notes/roadmap/assiduidade]].

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/work-schedules` | `ADMIN` (paginado, ordenado por nome) |
| GET | `/attendance/work-schedules/deleted` | `ADMIN` — zona de recuperação |
| GET | `/attendance/work-schedules/{id}` | `ADMIN` |
| POST | `/attendance/work-schedules` | `ADMIN` → `201` |
| PUT | `/attendance/work-schedules/{id}` | `ADMIN` |
| DELETE | `/attendance/work-schedules/{id}` | `ADMIN` → `204`, **soft-delete** |
| POST | `/attendance/work-schedules/{id}/restore` | `ADMIN` |

O corpo de `POST`/`PUT` traz **sempre a lista completa de dias** — gravar substitui a lista, não a
acumula: "deixar de trabalhar à sexta" é apagar o dia, não editá-lo. `weekday` é o nome do dia
(`"MONDAY"`…`"SUNDAY"`), e `startTime`/`endTime` vêm como `"HH:mm"`:

```json
{
  "name": "08–17 c/ almoço 12–13",
  "notes": null,
  "days": [
    { "weekday": "MONDAY", "startTime": "08:00", "lunchStart": "12:00", "lunchEnd": "13:00", "endTime": "17:00" }
  ]
}
```

`lunchStart`/`lunchEnd` (desde a `V48`, 2026-11-20): as duas ou nenhuma — sem almoço é um dia de um só
período (sábado de manhã). Substituíram o `breakMinutes` no pedido: o almoço pica-se, e o horário diz
**quando** devia ser. A resposta acrescenta `breakMinutes` (derivado do almoço; a coluna fica na BD só
para o código anterior à `V48`), `expectedMinutes` por dia e `weeklyMinutes` no horário, já sem o
almoço — são derivados.

### Códigos de erro

| Código | Quando |
|---|---|
| `SCHED_001` | Horário não encontrado (ou apagado, nas rotas que só veem os vivos) |
| `SCHED_002` | Já existe um horário com este nome entre os vivos |
| `SCHED_004` | O mesmo dia da semana aparece duas vezes |
| `SCHED_005` | Hora de saída não é depois da entrada — **um dia de trabalho não atravessa a meia-noite** |
| `SCHED_006` | Já não é lançado desde a `V48` (era "pausa maior que o dia"); fica reservado |
| `SCHED_009` | Almoço só com início ou só com fim, ou fora do dia (`start < lunchStart < lunchEnd < end`) |
| `SCHED_008` | Restaurar um horário que não está apagado |

`SCHED_003` não existe: "horário sem dias" é apanhado pelo `@NotEmpty` do DTO e volta como erro de
campo. `SCHED_007` está reservado para "horário já atribuído, logo imutável", que entra com a tabela
`employment`.

## Emprego (`EmploymentController`, `/attendance/employments`)

Os dados de emprego de cada funcionário (`V43`). **As condições têm histórico**: mudar o horário ou os
dias de férias não reescreve o passado — fecha o período em vigor no dia anterior e abre um novo, para
que um relatório de janeiro continue correto depois de uma mudança em março.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/employments` | `ADMIN` |
| GET | `/attendance/employments/{profileId}` | `ADMIN` |
| POST | `/attendance/employments` | `ADMIN` → `201` (cria o vínculo + o primeiro período) |
| PUT | `/attendance/employments/{profileId}/dates` | `ADMIN` — só `hiredAt`/`endedAt`, por query param |
| POST | `/attendance/employments/{profileId}/terms` | `ADMIN` — **muda as condições a partir de uma data** |

O `POST .../terms` é o único caminho para mudar horário ou dias de férias. Não há `PUT` de um período:
alterar um período já decorrido é exactamente o que o histórico existe para impedir.

| Código | Quando |
|---|---|
| `ATT_001` | O funcionário não tem dados de emprego |
| `ATT_002` | Já tem — um funcionário só tem um registo de emprego |
| `ATT_003` | Um período (ou a data de fim) começa antes da admissão |
| `ATT_004` | O período novo não começa depois do que está em vigor |
| `ATT_005` | Não há período em vigor, logo não há horário atribuído |

## Picagens (`TimeEntryController`, `/attendance/time-entries`)

As picagens (`V43`). `source` é sempre `MANUAL` nesta fase e **não vem do cliente** — o método de
registo é um facto de como o registo entrou, não uma escolha de quem o grava; quando houver QR, é o
endpoint do QR que o define.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/time-entries?profileId=` | `ADMIN` (paginado) |
| GET | `/attendance/time-entries/day?profileId=&day=` | `ADMIN` — o dia local, 00:00 a 00:00 em `Europe/Lisbon` |
| GET | `/attendance/time-entries/team-day?day=` | `ADMIN`: `[{ profileId, profileName, scheduledStart, entries[] }]`, uma linha por pessoa com ficha nesse dia (`TeamDayService`, duas consultas para a equipa toda). `scheduledStart` é a hora de entrada que o horário prevê (null = folga ou sem horário). Serve o cartão "Quem está" do painel Hoje: a obra de quem está a trabalhar é a da **última entrada**, que o relatório do mês não tem (só guarda pares fechados) |
| GET | `/attendance/time-entries/deleted?profileId=` | `ADMIN` — zona de recuperação |
| GET | `/attendance/time-entries/{id}` | `ADMIN` |
| GET | `/attendance/time-entries/{id}/revisions` | `ADMIN` — **o rasto de auditoria** |
| POST | `/attendance/time-entries` | `ADMIN` → `201` |
| PUT | `/attendance/time-entries/{id}` | `ADMIN` — corrigir (grava revisão) |
| DELETE | `/attendance/time-entries/{id}?reason=` | `ADMIN` → `204`, **soft-delete** |
| POST | `/attendance/time-entries/{id}/restore?reason=` | `ADMIN` |

Não existe endpoint de apagar a sério. A resposta traz `localDate` — o dia a que a picagem pertence em
`Europe/Lisbon`, que **não** é o dia do `happenedAt` em UTC.

### Códigos de erro

| Código | Quando |
|---|---|
| `ATT_010` | Picagem não encontrada |
| `ATT_011` | Fora de sequência — uma entrada tem de ser seguida de uma saída, e a primeira picagem do dia é uma entrada. Validado também ao inserir no meio de um dia já preenchido |
| `ATT_012` | Já existe uma picagem deste funcionário neste instante |
| `ATT_013` | Restaurar uma picagem que não está anulada |
| `ATT_014` | Picagem antes da data de admissão. Sem dados de emprego não se valida — registar antes de criar a ficha não é erro |

A sequência é avaliada **dentro do dia local**: um dia de trabalho não atravessa a meia-noite (decisão
de 2026-10-06), por isso cada dia começa a zero e um dia mal preenchido não contamina o seguinte.

## As minhas férias e horas (`MyAttendanceController`, `/attendance/me`)

Fase 5b (2026-11-20 e 2026-11-23): o funcionário vê as **suas** férias e horas, e **pede férias**.
`ADMIN` ou `EMPLOYEE` (na classe); o perfil vem sempre da sessão, nenhuma rota recebe um id de
perfil. Página `/backoffice/ferias` ("Férias e horas"): separador Férias (saldo, calendário do mês,
lista do ano, "Pedir férias", "Anular" num pedido pendente) e separador Horas (o mês dia a dia).

| Método | Rota | O quê |
|---|---|---|
| GET | `/attendance/me/absences?from=&to=` | As minhas ausências no intervalo (resumo, sem documentos); `ABS_011` se `to < from` ou mais de 400 dias |
| GET | `/attendance/me/vacation-balance?year=` | O meu saldo de férias (o mesmo `VacationBalanceDTO` do admin) |
| GET | `/attendance/me/holidays?from=&to=` | Os feriados do intervalo, nacionais e municipais |
| GET | `/attendance/me/summary/month?month=aaaa-mm` | As minhas horas do mês: o mesmo `AttendanceSummaryDTO` de `/attendance/summary/month` |
| GET | `/attendance/me/vacation-requests/preview?startsOn=&endsOn=&halfDay=` | `{ year, days, available }`: os dias úteis que o pedido gastaria no ano em que começa, e o disponível antes dele. É o **aviso** de saldo do formulário. Um pedido acima do saldo **não é recusado** (o `ABS_017` continua reservado) |
| POST | `/attendance/me/vacation-requests` | `{ startsOn, endsOn, halfDay, note }` → `201` com a ausência: sempre `VACATION`, sempre `PENDING`, `requestedBy` = o próprio. Mesmas regras do registo pelo admin (`ABS_011`/`012`/`013`/`016`). Avisa os `ADMIN` (`absence_requested`) |
| DELETE | `/attendance/me/vacation-requests/{id}` | Anula (soft delete) um pedido **meu** ainda `PENDING` → `204`. De outra pessoa → `ABS_010` (não 403, para não confirmar que existe); já decidido → `ABS_014` |

Outras ausências (baixa, faltas) e aprovar continuam a ser do admin (`/attendance/absences`). Aprovar ou
recusar avisa o funcionário (`absence_decided`), a não ser que tenha sido ele a decidir.

## Picar: QR e localização (`ClockController`, `/attendance/clock`)

A fase 5 da assiduidade (`V49`, 2026-11-20): o funcionário lê com a câmara do telemóvel o QR colado
na obra, entra com a **sua** conta (`EMPLOYEE`) e confirma com um toque. O QR leva
`<APP_FRONTEND_URL>/picar?c=<código>`, onde o código é **opaco** (32 caracteres aleatórios,
`attendance.enterprise_clock_code`) e não o id da obra, para que um QR partilhado se possa invalidar.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/clock/preview?code=` | `ADMIN`, `EMPLOYEE` — `{ enterpriseId, enterpriseName, nextDirection, today[] }` |
| POST | `/attendance/clock` | `ADMIN`, `EMPLOYEE` — `{ code, direction }` → `201` com a picagem (`source = QR`, `registeredByName` null = o próprio) |
| GET | `/attendance/clock/me/today` | `ADMIN`, `EMPLOYEE` — as minhas picagens de hoje |
| GET | `/attendance/clock/options` | `ADMIN`, `EMPLOYEE` — `{ gpsAvailable }`: há pelo menos uma obra aberta com GPS ligado e coordenadas (o `/picar` só mostra o botão "Picar por localização" com isto) |
| POST | `/attendance/clock/gps/preview` | `ADMIN`, `EMPLOYEE` — `{ latitude, longitude, accuracyM }` → `{ candidates[{ enterpriseId, enterpriseName, distanceM, radiusM }], nearest{ enterpriseName, distanceM, radiusM } | null, inaccurate, nextDirection, today[] }`. **Estar fora não é erro**: lista vazia. `nearest` só sem candidatas, e nunca com as coordenadas da obra. `POST` para a posição não ir num URL |
| POST | `/attendance/clock/gps` | `ADMIN`, `EMPLOYEE` — `{ enterpriseId, latitude, longitude, accuracyM, direction }` → `201` com a picagem (`source = GPS`, evidência `gps*` preenchida). Recalcula tudo, não confia no preview |
| GET | `/attendance/clock/codes/{enterpriseId}` | `ADMIN` — `{ enterpriseId, enterpriseName, url, generatedAt }`, ou **`204`** se a obra ainda não tem QR. **Ler não cria**. `generatedAt` é a data do QR atual, que muda a cada "Gerar novo QR" (`V50`) |
| GET | `/attendance/clock/codes/{enterpriseId}/qr.png` | `ADMIN` — PNG 800×800, correção H, `Cache-Control: no-store`; `ATT_025` se não há QR |
| POST | `/attendance/clock/codes/{enterpriseId}` | `ADMIN` — **cria** o QR da obra ou **substitui** o atual (o antigo deixa de picar logo) |
| GET | `/attendance/clock/settings/{enterpriseId}` | `ADMIN` — `{ enterpriseId, qrEnabled, gpsEnabled, gpsRadiusM, hasCoordinates }`. Sem configuração devolve os valores por omissão (`true`, `false`, `100`): **ler não cria** (`V57`) |
| PUT | `/attendance/clock/settings/{enterpriseId}` | `ADMIN` — `{ qrEnabled, gpsEnabled, gpsRadiusM }`, cria ou atualiza. `ATT_032` com os dois desligados; `ATT_031` a ligar o GPS sem coordenadas na obra; raio fora de 25-1000 → `fieldErrors`. Fica no `activity_log` como edição da obra ("Métodos de picagem") |

- **Sempre sobre o próprio**: o perfil vem da sessão, nenhuma rota recebe um id de perfil. Não há
  IDOR possível.
- **A direção não se escolhe**: é o contrário da última picagem de hoje (o dia começa por `IN`). O
  cliente envia a que mostrou ("Picar ENTRADA"), e o backend volta a conferi-la: se já não bater
  (duplo toque, página antiga) → `ATT_023`, e nada é gravado.
- **O instante é o do servidor**, truncado ao segundo, e nunca o do telemóvel.
- As regras do registo pelo admin aplicam-se igual: admissão (`ATT_014`) e sequência (`ATT_011`).
  A revisão `CREATE` fica com o próprio como autor e razão "QR da obra" ou "Localização".
- **`url` depende de `APP_FRONTEND_URL`**: um QR gerado pelo backend local aponta para
  `localhost`, e o modal avisa. Os QR imprimem-se a partir da app online.

**Por localização** (`V57`, 2026-12-03, [[../notes/roadmap/picagem-por-localizacao]]): cada obra liga
QR e/ou localização em `/settings` (os dois podem estar ligados). O centro do raio é a localização da
obra. A regra é **estrita**: conta só se `distância ≤ raio` **e** `precisão ≤ raio` (com ±150 m num raio
de 100 m não se sabe se está dentro). O `POST /gps` revalida por esta ordem: obra aberta (`ATT_021`),
GPS ligado e com coordenadas (`ATT_029`), ficha (`ATT_022`), precisão (`ATT_028`), distância
(`ATT_027`), depois direção (`ATT_023`) e intervalo (`ATT_024`) como no QR. A distância é haversine
(`util/GeoDistance`), arredondada ao metro. O `TimeEntryResponseDTO` leva `gpsLatitude`,
`gpsLongitude`, `gpsAccuracyM` e `gpsDistanceM` (null fora do GPS). O que se guarda e quem o vê:
[[security]] → "Localização dos trabalhadores".

| Código | Quando |
|---|---|
| `ATT_020` | Código desconhecido (nunca foi de nenhuma obra, ou substituído antes da `V52`) |
| `ATT_026` | Código **substituído** por um "Gerar novo QR" (`attendance.retired_clock_code`, `V52`). No `preview` regista a tentativa e avisa os `ADMIN` (`clock_retired_qr`); no `POST` só recusa. Vem **antes** do `ATT_022`: avisa mesmo sem ficha de emprego |
| `ATT_021` | Obra `archived` ou `deleted` |
| `ATT_022` | Sem ficha de emprego, ou com `ended_at` antes de hoje / `hired_at` depois de hoje. **Ao contrário** do registo pelo admin, aqui a ficha é obrigatória |
| `ATT_023` | A direção enviada já não é a próxima |
| `ATT_024` | Menos de 1 minuto desde a última picagem (`ClockService.MIN_GAP`) |
| `ATT_025` | Pedir o PNG de uma obra que ainda não tem QR |
| `ATT_027` | `POST /gps` a mais do que o raio da obra |
| `ATT_028` | `POST /gps` com precisão pior do que o raio |
| `ATT_029` | `POST /gps` numa obra sem GPS ligado ou sem coordenadas (a mesma mensagem: para o trabalhador é igual) |
| `ATT_030` | O QR da obra está **desligado** (`enterprise_clock_settings.qr_enabled = false`) — no `preview` e no `POST`. O código mantém-se, para quando se voltar a ligar |
| `ATT_031` | `PUT /settings` com `gpsEnabled` numa obra sem latitude/longitude |
| `ATT_032` | `PUT /settings` com os dois métodos desligados |

Há **duas formas de chegar à picagem**, que dão no mesmo: (1) ler o QR com a app da câmara do telemóvel, que abre `/picar?c=…` sem abrir a app primeiro; (2) o botão **"Picar ponto"** no ecrã inicial de um `EMPLOYEE`, que abre `/picar?ler=1` e lê o QR com a câmara dentro da app (`QrScanner`, `jsqr` — o `BarcodeDetector` não existe no Safari do iPhone; a câmara só abre em HTTPS). Depois de picar, "Ler o QR de outra obra" serve a troca de obra ao almoço.

No Backoffice: a página **`/picar`** (fora do `AppLayout`, feita para telemóvel) — está no `SpaController` e no `SecurityConfig.SPA_PATHS`, sem o que dava 404 online e, para o admin, o
passo **"QR de picagem"** no drawer da obra (último passo, só `ADMIN`): "Criar QR" numa obra sem QR; com QR, imprimir, copiar link e "Gerar novo QR". Fora da lista de obras de propósito — define-se uma vez e raramente se mexe (decisão do utilizador, 2026-11-20).
A página recupera a sessão pelos cookies quando o separador vem sem `sessionStorage`; sem sessão,
guarda `after_login` e vai ao login, que volta à picagem.

## Resumos de assiduidade (`AttendanceSummaryController`, `/attendance/summary`)

Horas, extras, atrasos e faltas. **Só leitura, porque nada disto está guardado**: é tudo derivado das
picagens e do horário que estava em vigor em cada dia. Um total gravado ficaria a mentir na primeira
correção a uma picagem, e corrigir picagens é uma funcionalidade.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/summary/day?profileId=&day=` | `ADMIN` — devolve um dia |
| GET | `/attendance/summary/week?profileId=&day=` | `ADMIN` — a semana ISO (segunda a domingo) desse dia |
| GET | `/attendance/summary/month?profileId=&month=YYYY-MM` | `ADMIN` |
| GET | `/attendance/summary/range?profileId=&from=&to=` | `ADMIN` |

Cada dia traz `workedMinutes`, `expectedMinutes`, `overtimeMinutes`, `latenessMinutes`, `firstIn`,
`lastOut`, `incomplete`, `lunchNotClocked`, `needsAttention`, `enterprises` (os minutos do dia por obra, com a pausa já
repartida — somam `workedMinutes`; ver "Relatórios de assiduidade") e um `status`:

| `status` | Significado |
|---|---|
| `WORKED` | Há picagens no dia |
| `MISSING` | O horário previa trabalho e não há picagem nenhuma, num dia que **já chegou** (hoje incluído) — **falta por justificar** |
| `UPCOMING` | O horário prevê trabalho mas o dia é **depois de hoje** (fuso `app.attendance.zone`). Desde 2026-11-01 — antes era `MISSING`, e um relatório a meio do mês mostrava faltas para os dias que faltavam. Conta nas horas previstas, **não** nas faltas; no `.xlsx` sai "Por acontecer" |
| `NOT_SCHEDULED` | O horário não previa trabalho (fim de semana, horário parcial). **Não é falta** |
| `NO_SCHEDULE` | Não há horário atribuído a cobrir o dia (antes da admissão, ou sem ficha de emprego). Nem falta nem previsão |

Como os números saem:
- **horas trabalhadas** = soma dos pares entrada→saída. **Desde 2026-11-20 o almoço pica-se** (entrada e
  saída de manhã e de tarde, e a obra pode mudar entre as duas), por isso o intervalo já não conta e não
  há desconto. Só quando o almoço **não foi picado** — um par cobre a janela `lunchStart`–`lunchEnd`
  inteira — se desconta a pausa do horário, e o dia sai `lunchNotClocked` + `incomplete` para o admin
  acrescentar as duas picagens; feito isso, conta o que foi picado. Um almoço picado mais curto ou mais
  tarde conta como foi picado.
- **atraso** = primeira entrada depois da `start_time` do horário, **mais** o regresso do almoço: a
  primeira entrada depois de `lunchStart` (que não seja a primeira do dia) depois de `lunchEnd`. Uma
  troca de obra a meio da manhã não conta. Chegar adiantado dá 0, não negativo.
- **extra** = o que passa das horas previstas. Trabalhar num dia não previsto conta tudo como extra.
- **`incomplete`** = número ímpar de picagens (alguém esqueceu-se de picar a saída), **ou** almoço por
  picar (`lunchNotClocked`). No `.xlsx`, a coluna "Incompleto" diz "Almoço por picar" neste caso. O par fechado
  continua a contar; a picagem sem par é ignorada em vez de o dia ser descartado.
- **`scheduleChanges`** no resumo = quantas mudanças de horário o período atravessou. Mais de zero quer
  dizer que os totais somam dias calculados com horários diferentes — e isso diz-se, não se esconde.

O cálculo lê o horário **por dia** (`EmploymentTerm.termOn`), não uma vez para o período: é o que faz um
mês que atravessa uma mudança de condições ser calculado com o horário certo em cada metade.

## Relatórios de assiduidade (`AttendanceReportController`, `/attendance/reports`)

O fecho do mês — fase 4, a que substitui de facto a Sesame. **Sem lógica nova**: os números por pessoa
são os do `/attendance/summary/month`, e os por obra são os mesmos dias reagrupados, por isso as duas
vistas batem sempre certo.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/reports/month?month=YYYY-MM` | `ADMIN` — `{ from, to, employees[], enterprises[] }` |
| GET | `/attendance/reports/month/export?month=YYYY-MM` | `ADMIN` — `Assiduidade - YYYY-MM.xlsx`. **Entra no rate limiting** dos exports |

- **`employees`** = um resumo mensal (o mesmo `AttendanceSummaryDTO`, com os dias) por cada pessoa com
  vínculo em **algum** dia do mês — quem entrou ou saiu a meio também fecha o mês.
- **`enterprises`** = por obra: `workedMinutes` e, por pessoa, minutos e dias lá trabalhados. Ordenadas
  por nome; `enterpriseId`/`enterpriseName` null é **"sem obra"** (picagens sem obra) e vem no fim.
- **A obra de um par entrada→saída é a da entrada.** Com o almoço picado não há pausa a repartir. Quando
  há (almoço por picar), desconta-se ao dia, não a um par, por isso **reparte-se pelas obras do dia na proporção do tempo em cada uma** (decisão de
  2026-10-07); o resto da divisão inteira vai para a obra com mais tempo. A soma por obra = o total
  do funcionário, sempre.

O `.xlsx` (gerado a pedido — a prova é a base de dados com as revisões; o ficheiro é uma vista dela)
tem cinco folhas: **Por funcionário**, **Por obra** (linha de total a negrito + as pessoas), **Dias**
(pessoa × dia, com as obras do dia), **Picagens** (todas, **incluindo as anuladas**, com "Anulada em")
e **Correções** (o `time_entry_revision` dessas picagens, com o estado *anterior* de cada alteração).
Horas como `[h]:mm` (somáveis no Excel); datas e horas em **hora de Lisboa**, nunca UTC.

## Feriados (`HolidayController`, `/attendance/holidays`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/holidays` (opcional `?from=&to=`) | `ADMIN` |
| GET | `/attendance/holidays/{id}` | `ADMIN` |
| POST | `/attendance/holidays` | `ADMIN` → `201` |
| PUT | `/attendance/holidays/{id}` | `ADMIN` |
| DELETE | `/attendance/holidays/{id}` | `ADMIN` → `204` (apagar a sério: um feriado errado não tem de ficar guardado) |

`scope` é `NATIONAL` ou `MUNICIPAL`. O concelho é **obrigatório** nos municipais (`ABS_003`) e
**recusado** nos nacionais (`ABS_004`) — um municipal sem concelho não se sabe onde se aplica, e um
nacional com concelho é contraditório. Mudar um municipal para nacional limpa o concelho.

## Ausências e férias (`AbsenceController`, `/attendance/absences`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/attendance/absences?profileId=&from=&to=` | `ADMIN` |
| GET | `/attendance/absences/team?from=&to=[&status=]` | `ADMIN` — **os dados do mapa de equipa** (o mapa é frontend) |
| GET | `/attendance/absences/pending` | `ADMIN` — o que está à espera de decisão |
| GET | `/attendance/absences/{id}` | `ADMIN` — detalhe, **com os justificativos assinados** |
| GET | `/attendance/absences/balance?profileId=[&year=]` | `ADMIN` — saldo de férias em dias úteis |
| POST | `/attendance/absences` | `ADMIN` → `201`, nasce `PENDING` |
| PUT | `/attendance/absences/{id}` | `ADMIN` — só enquanto `PENDING` |
| POST | `/attendance/absences/{id}/approve` | `ADMIN` |
| POST | `/attendance/absences/{id}/reject` | `ADMIN` |
| POST | `/attendance/absences/justify?profileId=&day=&type=[&note=]` | `ADMIN` → `201` — **justificar uma falta** |
| DELETE | `/attendance/absences/{id}` | `ADMIN` → `204`, soft-delete |
| POST | `/attendance/absences/{id}/restore` | `ADMIN` |
| POST | `/attendance/absences/{id}/documents` (multipart `file`) | `ADMIN` → `201` |
| DELETE | `/attendance/absences/{id}/documents/{documentId}` | `ADMIN` → `204` (apaga também no Storage) |

Decisões que explicam a forma destas rotas:

- **Nasce sempre `PENDING`, e aprovar é um passo à parte.** É o que faz o ato de decidir ficar
  registado com quem e quando. Só `APPROVED` faz o dia deixar de ser falta.
- **Justificar uma falta é criar uma ausência aprovada que cobre o dia** — não há um estado "falta
  justificada" em separado, porque a ausência *é* a justificação. Duas fontes de verdade para o mesmo
  dia divergiriam.
- **Uma falta `UNJUSTIFIED` continua a contar como falta.** Registá-la serve para ficar documentada,
  não para a esconder.
- **Sobreposições são recusadas na marcação** (`ABS_013`): duas ausências sobrepostas não têm
  significado — qual delas explicaria o dia? Uma ausência `REJECTED` não bloqueia.
- **Na lista os justificativos não vêm; no detalhe vêm assinados.** Assinar os documentos de um ano de
  ausências que ninguém vai abrir é trabalho deitado fora, como nas faturas.
- Justificativo: PDF ou imagem (`ABS_021`), 25 MB, bucket `documents`, chave
  `attendance/absence/<id>/<8 chars>_<nome>`. **Validado antes de subir** — subir primeiro deixa órfãos
  no bucket, que foi o que aconteceu com as faturas a 2026-09-18.

### Saldo de férias

Conta **dias úteis**, não dias de calendário: 22 é o mínimo legal em dias úteis. Por isso o saldo
precisa do horário (que dias da semana a pessoa trabalha) e dos feriados — 5 dias de férias que
atravessam um feriado descem **4** ao saldo, e uns que atravessam o fim de semana não gastam sábado nem
domingo. `PENDING` desconta do `available` (senão marcava-se o dobro dos dias que se tem e só se
descobria ao aprovar); `APPROVED` conta em `taken`. Meio dia conta 0,5. Umas férias que atravessam o
ano só gastam, em cada ano, os dias que nele caem.

### Códigos de erro

| Código | Quando |
|---|---|
| `ABS_001`–`ABS_004` | Feriado: não encontrado, duplicado na data+âmbito, concelho em falta, concelho a mais |
| `ABS_010` | Ausência não encontrada |
| `ABS_011` | Data de fim antes da de início |
| `ABS_012` | Meio dia num intervalo de vários dias |
| `ABS_013` | Sobreposição com outra ausência não recusada |
| `ABS_014` | Já foi aprovada ou recusada (editar e decidir só valem enquanto `PENDING`) |
| `ABS_015` | Restaurar uma ausência que não está anulada |
| `ABS_016` | Ausência antes da data de admissão |
| `ABS_020`/`ABS_021` | Justificativo não encontrado / tipo não permitido |

`ABS_017` está **reservado** para "saldo de férias insuficiente": bloquear a marcação por saldo é uma
decisão de negócio que ainda não foi tomada. Hoje o saldo pode ficar negativo e mostra-se como está, em
vez de recusar algo que o utilizador pode querer fazer de propósito.

## Notificações (`NotificationController`, `/notifications`)

Avisos in-app para utilizadores **internos**. O item original do backlog dizia "notificações
para o cliente", mas não existe cliente no modelo nem papel externo (`role_enum` é
`ADMIN`/`EMPLOYEE`) — ficou esclarecido a 2026-08-18 que o destinatário é sempre um `profile`.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/notifications` | `ADMIN` ou `EMPLOYEE` — só as próprias, mais recentes primeiro (`page`/`size`) |
| GET | `/notifications/unread-count` | `ADMIN` ou `EMPLOYEE` — `{ "count": n }`, é o contador do sino |
| PATCH | `/notifications/{id}/read` | `ADMIN` ou `EMPLOYEE` — só as próprias |
| PATCH | `/notifications/read-all` | `ADMIN` ou `EMPLOYEE` — `{ "updated": n }` |

**O destinatário vem sempre do token, nunca do URL** — não há rota para ver as notificações de
outra pessoa, nem sequer para `ADMIN`. Marcar como lida uma notificação alheia devolve
`NOTIF_001` (*não encontrada*) e **não** um 403: distinguir "não é tua" de "não existe"
confirmaria a existência a quem não devia sequer saber disso.

### Quem gera notificações

| Tipo | Quando | Para quem |
|---|---|---|
| `task_assigned` | `POST /tasks` e `PUT /tasks/{id}` | Os atribuídos, **menos** os que já estavam atribuídos antes e **menos** quem fez a atribuição |
| `budget_item_deadline` | Job agendado (`BudgetItemDeadlineNotifierConfig`, 07:00 diário **e no arranque**) — rubricas `ITEM` vivas, de obras que não estejam `completed`/`archived`/`deleted`, com `end_date` entre hoje e hoje+N (`APP_BUDGET_DEADLINE_DAYS_AHEAD`, 7 por omissão) | **Todos os `ADMIN` e `ACCOUNTANT` desbloqueados** (`ProfileRole.WORKS_MANAGERS`), uma vez por rubrica e destinatário (dedupe `existsByRecipientIdAndTypeAndEntityId`); adiar a data de uma rubrica já avisada **não** gera aviso novo |
| `invoice_approved` | `PATCH /construction-invoices/{id}/payment-approval` com `approved=true`, **só na passagem** de por aprovar a aprovada (reaprovar não avisa). Faturas de obras `is_test` não avisam | **Todos os `ACCOUNTANT` desbloqueados, menos quem aprovou** (não os `ADMIN`: é a contabilidade que paga). Texto: fornecedor · número · obra (ou "Empresa"). Link: `/backoffice/invoices/outstanding?approved=true`, que abre "A pagar" já filtrado nas aprovadas |
| `absence_requested` | `POST /attendance/me/vacation-requests` (o funcionário pede férias) | **Todos os `ADMIN` desbloqueados**, menos o próprio. Texto: "<funcionário> pediu férias de <dd/mm/aaaa> a <dd/mm/aaaa>." (ou "a <dia> (manhã)"). Link: `/team/absences` |
| `absence_decided` | `POST /attendance/absences/{id}/approve` e `/reject` (qualquer ausência, não só as pedidas pelo próprio) | **O funcionário da ausência**, a não ser que tenha sido ele a decidir. Texto: "O seu pedido de férias/ausência … foi aprovado/recusado." Link: `/backoffice/ferias` |
| `clock_retired_qr` | `GET /attendance/clock/preview` com um código já substituído (`ATT_026`) — **uma vez por funcionário, código e dia** (dedupe pela unique de `attendance.retired_clock_code_attempt`). Um código inventado (`ATT_020`) não avisa | **Todos os `ADMIN` desbloqueados**. Texto: "<funcionário> tentou picar na obra <X> com um QR antigo (substituído a <data>)". Link: `/team/time-entries?profile=<id>&day=<aaaa-mm-dd>`, que abre o dia desse funcionário para picar à mão. **Exceção à regra da mesma transação**: grava-se em `REQUIRES_NEW` (`RetiredClockCodeAlertService`), porque o que a origina é um erro que desfaz a transação do pedido |

> O `budget_item_deadline` corre também no arranque porque a app não está ligada 24h por dia —
> um cron às 7h numa app que só arranca às 9h nunca dispararia. O link é a página do orçamento da
> obra (`/backoffice/empreendimentos/{id}/budget`), sem realçar a rubrica. Decisões de 2026-09-16.


A escrita acontece **na mesma transação** da operação que a originou: se a tarefa não for
gravada, a notificação também não existe.

## Localizações (`LocationController`, `/locations`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/locations` | autenticado |
| POST | `/locations` | autenticado |
| GET | `/locations/{id}` | autenticado |
| PATCH | `/locations/{id}` | autenticado |
| GET | `/locations/countries` | autenticado |
| GET | `/locations/cities` | autenticado |
| GET | `/locations/municipalities` | autenticado |
| GET | `/locations/parishes` | autenticado |

## Registo de atividade (`ActivityLogController`, `/activities`)

| Método | Rota | Acesso |
|---|---|---|
| GET | `/activities/recent` | `ADMIN` ou `EMPLOYEE` |
| GET | `/activities/user/{userId}` | `ADMIN` ou `EMPLOYEE` |
| GET | `/activities/entity/{entityType}/{entityId}` | `ADMIN` ou `EMPLOYEE` |
| POST | `/activities/filter` | `ADMIN` ou `EMPLOYEE` |

---

## Backups (`BackupController`, `/backups`)

Um download à mão de obras e lotes, num só zip, com a data do backup no nome das pastas. Não substitui
a cópia de segurança técnica ([[operations]]): leva faturas e orçamentos, não utilizadores nem
assiduidade. Desenho em `notes/roadmap/backups.md`.

| Método | Rota | Acesso | Descrição |
|---|---|---|---|
| POST | `/backups/preview` | `ADMIN` | O que o backup vai levar. Não vai ao Storage e não conta para o limite de exportações |
| POST | `/backups/download` | `ADMIN` | `application/zip` em streaming. Conta para o `ExportRateLimitFilter` (`429`, `ERR_011`) |

**Pedido das duas rotas**: `{ all, selections: [{ enterpriseId, budgetId? }], includeCompany, includeUnidentified, includeWorkbooks, includeDocuments }`.
Com `all`, a API ignora `selections` e os dois `include*` de âmbito e leva todas as obras ativas com
`is_test = false`, as despesas da empresa e a quarentena.

**Resposta do preview**: `{ fileName, folders: [{ name, workbookName, documentCount, invoicesWithoutDocument, warnings }], totalDocuments, warnings }`.
Conta ficheiros e não MB, porque a tabela de documentos não guarda o tamanho. `warnings` da raiz diz o que ficou de fora.

**Nome do zip**: uma só pasta de topo dá `<pasta>.zip`; várias dão `Backup Vilatro - <AAAA-MM-DD>.zip`.
A data é a de Lisboa no momento do pedido. Uma obra de teste, só possível se escolhida à mão, leva `TESTE - `.

| Seleção | Pasta | Excel |
|---|---|---|
| Obra com até um lote | `<Obra> - <data>/` | `Despesas - <Obra>.xlsx`, com todas as faturas |
| Obra com vários lotes | `<Obra> - <data>/<Lote>/` por lote | `Orçamento - <Obra> - <Lote>.xlsx`, com as faturas desse lote, associadas ou não |
| O mesmo, faturas sem lote | `<Obra> - <data>/Sem lote/`, só se existirem | `Despesas - <Obra> - Sem lote.xlsx` |
| Um lote escolhido à mão | `<Obra> - <Lote> - <data>/` | como o lote acima; o preview avisa se a obra tiver faturas sem lote |
| Despesas da empresa | `Despesas da empresa - <data>/` | `Despesas da empresa.xlsx` |
| Quarentena | `Faturas por identificar - <data>/` | `Faturas por identificar.xlsx` |

Os documentos vão para `Faturas/Lançadas/` dentro de cada pasta, exceto na quarentena, que no vault é só `Lançadas/`.
Sem orçamento só sai a folha `Despesas`. Sem orçamento nem faturas não há pasta, e o preview avisa. O mesmo com a
empresa ou a quarentena sem faturas.

**Falhas a meio**: os cabeçalhos já seguiram, por isso um documento que o Storage não devolva vai para o
`_EM-FALTA.txt` dessa pasta, e um Excel que não se gere vai para o `_ERROS.txt` na raiz do zip.

**Limite conhecido**: numa obra com vários lotes, uma despesa numa rubrica eliminada fica no Excel "Sem lote", e o
PDF dela na pasta do lote. Se a obra não tiver faturas sem lote, essa pasta não existe e a linha não sai em nenhum Excel.

| Código | HTTP | Quando |
|---|---|---|
| `BACKUP_001` | 400 | Sem seleção e sem `all` |
| `BACKUP_002` | 400 | Sem Excel nem ficheiros |
| `BACKUP_003` | 400 | Um lote que não é da obra, ou a obra e um lote dela ao mesmo tempo |
| `BACKUP_004` | 400 | `/download` de uma seleção sem nada para levar. O `/preview` responde na mesma, com os avisos |
| `BUDGET_ENTERPRISE_NOT_FOUND` | 400 | Obra que não existe |

---

## Provedores de email (`EmailProviderController`, `/settings/email-providers`)

A configuração SMTP em `settings.email_providers`. A tabela existe desde a `V7`, mas até à `V21`
**só era lida**: entrava por `INSERT` à mão e, sem uma linha lá, o convite de funcionário falhava
com `EMAIL_002` sem forma de o resolver sem acesso à base de dados.

Tudo `ADMIN` — são credenciais de envio, e quem as controla controla os emails que saem em nome
da plataforma. Reforçado em dois sítios: `@PreAuthorize` na classe e `.requestMatchers("/settings/**").hasRole("ADMIN")`
no `SecurityConfig`.

| Método | Rota | Acesso |
|---|---|---|
| GET | `/settings/email-providers` | `ADMIN` — todos, o predefinido primeiro |
| GET | `/settings/email-providers/{id}` | `ADMIN` |
| POST | `/settings/email-providers` | `ADMIN` — devolve `201` |
| PUT | `/settings/email-providers/{id}` | `ADMIN` |
| PATCH | `/settings/email-providers/{id}/default` | `ADMIN` — passa a ser o predefinido; desmarca o anterior |
| PATCH | `/settings/email-providers/{id}/activate` | `ADMIN` |
| PATCH | `/settings/email-providers/{id}/deactivate` | `ADMIN` |
| POST | `/settings/email-providers/{id}/test` | `ADMIN` — envia email de teste; devolve `204` |
| DELETE | `/settings/email-providers/{id}` | `ADMIN` — devolve `204` |

**A password nunca sai.** O `EmailProviderResponseDTO` não a tem; traz `hasPassword: boolean` para
o formulário saber que já existe uma. Na escrita, o campo é obrigatório ao criar e opcional ao
editar — vir a `null`/vazio significa **manter a atual**, não apagar. Continua em texto simples na
coluna; encriptar em repouso ficou por fazer (ver [[notes/ToDo]]).

**Só um predefinido.** `EmailProviderService` desmarca os outros antes de marcar o novo; o índice
único parcial `uq_email_provider_single_default` (`V21`) é a rede por baixo. O **primeiro** provedor
criado nasce predefinido — sem isso configurava-se o SMTP e os emails continuavam a não sair, sem
nada a dizer porquê.

**O teste usa o provedor pedido, não o predefinido** — nem exige que esteja ativo. É o que permite
validar credenciais antes de as promover.

Códigos de erro: `EMAIL_001` (não encontrado), `EMAIL_002` (nenhum configurado), `EMAIL_003`
(predefinido desativado), `EMAIL_004` (falha no envio), `EMAIL_005` (falha no teste).

`EMAIL_002` e `EMAIL_003` são levantados **fora** do `try/catch` do envio, de propósito: falta de
configuração não é falha de envio, e antes saíam ambos como `ERR_001` ("erro interno do servidor"),
que não diz a ninguém que falta configurar o SMTP.

---

## Relacionado

- [[security.md]] — Regras de acesso completas e roles
- [[database.md]] — Entidades por trás destes endpoints
- [[architecture.md]] — Quem consome cada grupo de endpoints
- [[backend-conventions]] — Convenções e armadilhas do backend
- [[vault-sync-hooks]] — O hook que avisa quando um controller muda sem este ficheiro ser atualizado
