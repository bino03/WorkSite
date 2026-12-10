# 🔐 Segurança & Autenticação

Autenticação centralizada no backend (`managementapi`), baseada em JWTs emitidos pelo **Supabase**. Configuração em `SecurityConfig.java`. Idêntico ao fluxo do Property-Management original — ver [[../CLAUDE.md]] para o que foi mantido.

## Fluxo de autenticação

1. O Backoffice chama `POST /auth/login` e o backend troca as credenciais pelo Supabase Auth.
2. O token é devolvido em cookies HttpOnly (`access_token`, `refresh_token`).
3. Em todos os pedidos protegidos, o `CookieJwtFilter` promove o cookie para header `Authorization: Bearer {token}` antes do filtro OAuth2 correr.
4. O backend valida o token **localmente** contra o **JWKS** do projeto (`<SUPABASE_URL>/auth/v1/.well-known/jwks.json`, `NimbusJwtDecoder` com **ES256** — os projetos Supabase novos assinam com chave assimétrica, não com o segredo HS256 legado). O `SUPABASE_JWT_SECRET` continua a ser lido para `SupabaseProperties` mas não entra na validação.
5. `GET /auth/me` devolve o perfil (`role`, nome, foto) a partir da tabela `worksite.profile`.

## Autorização (roles)

- Todo o token válido recebe a authority `ROLE_AUTHENTICATED`.
- Roles adicionais (`ROLE_ADMIN`, `ROLE_EMPLOYEE`, `ROLE_ACCOUNTANT`) são derivadas de três fontes, por ordem: claim `role` no topo do JWT, `app_metadata.role`, e como fallback uma consulta a `worksite.profile.role`.
- O tipo `role_enum` na base de dados define `ADMIN`, `EMPLOYEE` e — desde a `V47` — `ACCOUNTANT`.
- Autorização fina feita maioritariamente por `@PreAuthorize` em cada controller/método (`hasRole('ADMIN')`, `hasAnyRole('ADMIN','EMPLOYEE')`, `isAuthenticated()`).

### Role `SITE_MANAGER` — gestor de obra (desde 2026-12-09, `V58`)

O gestor de obra, dono de uma folha de caixa (`notes/roadmap/folha-de-caixa.md`). **Não entra na app**:
é um perfil **sem conta** (`profile.auth_user_id` nulo), criado pelo ADMIN em `POST
/employees/site-managers`. Os quatro caminhos que escrevem uma role — convite, `/auth/admin/create`, `PUT
/employees/{id}` e `PATCH /employees/{id}/role` — recusam dar ou tirar `SITE_MANAGER` (`USER_037`, em
`SiteManagerRoleGuard`). Fica fora de `/employees/assignable` (não aparece nos seletores de tarefas,
ausências e picagens) e, sem conta, o Backoffice não lhe oferece bloquear. Existe para
identificar quem tem a caixa e para uma interface própria futura — nessa altura liga-se uma conta ao perfil
que já existe em vez de criar outro. As folhas de caixa são só `ADMIN` (package `cashsheet`, fora de
`enterprises.controller`, por isso fora do `WorksEndpointsRoleGuardTest`).

### O `EMPLOYEE` é a malta da obra (desde 2026-11-20)

Decisão do utilizador: "employee sempre foi o role dedicado para a malta da obra". **Pode**: picar o
ponto pelo QR (`/attendance/clock/**` sem `/codes`), ver as suas férias, ausências e feriados
(`/attendance/me/**`, só leitura), as suas tarefas (`/tasks`, mudar o estado), as notificações e o
próprio perfil (`/profile/myprofile` e `update*`). **Não pode**: nada do espaço Obras (obras,
orçamentos, despesas, faturas — incluindo as de obra, que até aqui carregava —, fornecedores), a
lista de funcionários (`/employees/**`), o histórico (`/activities/**`), as localizações
(`/locations/**`, que até esta data **não tinham controlo de role nenhum**) e a lista de todas as
contas (`/profile/agents`). Todas as rotas do próprio tiram o perfil da sessão, nunca do pedido.

`EmployeeAccessTest` guarda isto como o `AccountantAccessTest` guarda a contabilidade: nenhum endpoint
de `enterprises.controller` aceita um `EMPLOYEE`, e os que ele usa continuam abertos. No Backoffice, o
`AppLayout` esconde Obras/Faturas e manda para `/backoffice` quem não gere obras e abre um link
antigo; o `EMPLOYEE` vê "Picar ponto" e "Férias e horas".

### Role `ACCOUNTANT` — desde 2026-10-30 (`V47`)

Uma terceira role para a contabilidade. **No espaço Obras faz tudo o que o ADMIN faz** (obras,
orçamentos, despesas, faturas — incluindo despesas da empresa e quarentena —, pagamentos,
aprovação para pagamento, fornecedores, incidentes) e recebe os avisos de Obras (prazo de rubrica). **Fica de fora** do espaço Equipa (`/attendance/**`), das Definições
(`/settings/**`), das contas e convites (`/auth/admin/**`, escritas em `/employees`) e da gestão de
tarefas — em Tarefas comporta-se como EMPLOYEE. Não é trabalhador para a assiduidade.

**Exceção em Obras (2026-11-01):** a zona de recuperação do orçamento — `GET
/construction-budget/budgets/{id}/deleted` e `PATCH .../items/{id}/recover`, as rubricas eliminadas
que ficam 30 dias antes da purga — é só `ADMIN`. A contabilidade não vê nem repõe o que foi
eliminado; no Backoffice o botão "Eliminadas" só aparece ao ADMIN.

Como se aplica: `hasAnyRole('ADMIN','ACCOUNTANT')` explícito em cada `@PreAuthorize` de Obras (não
uma `RoleHierarchy`, que não consegue dizer "ADMIN só em Obras"), e `ACCOUNTANT` acrescentado a todo
o `hasAnyRole('ADMIN','EMPLOYEE')` (o `EMPLOYEE` saiu de Obras a 2026-11-20 — ver acima). Dois testes guardam isto sem contexto Spring nem BD — avaliam as
expressões `@PreAuthorize` com o `DefaultMethodSecurityExpressionHandler` (`security/PreAuthorizeEvaluator`
nos testes):

- `WorksEndpointsRoleGuardTest` — todo o endpoint de `enterprises.controller` tem `@PreAuthorize`, e
  nenhum aceita `ADMIN` sem aceitar `ACCOUNTANT`. É o que apanha um endpoint novo de Obras escrito só
  com `hasRole('ADMIN')`. As exceções escolhidas estão listadas por nome em `ADMIN_ONLY_BY_DECISION`.
- `AccountantAccessTest` — o que abre (faturas da empresa, pagamentos, aprovação) e o que continua
  fechado (todo o `/attendance/**`, `/settings/**`, `/auth/admin/**`, escritas em `/employees`,
  criar/apagar tarefas).

Nas Tarefas o comportamento de EMPLOYEE sai de graça: `AuthContext.isCurrentUserAdmin()` é `role ==
ADMIN`. Os avisos de Obras vão para `ProfileRole.WORKS_MANAGERS` (`ADMIN` + `ACCOUNTANT`). A
assiduidade lista quem tem `attendance.employment`, não por role — o ACCOUNTANT só lá aparece se o
ADMIN lhe criar uma ficha. No Backoffice, `useAuth().canManageWorks()` guarda Obras e `isAdmin()`
continua a guardar o resto. Desenho e fases em `notes/roadmap/role-accountant.md`.

### Regras globais (`SecurityConfig`)

| Padrão | Acesso |
|---|---|
| `/actuator/health` | público |
| `/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/accept-invite`, `/auth/forgot-password`, `/auth/reset-password` | público |
| `POST /auth/admin/**` | `ADMIN` |
| `/settings/**` | `ADMIN` — credenciais SMTP; reforçado com `@PreAuthorize` na classe |
| `/backups/**` | `ADMIN` — download em massa de todas as faturas; reforçado com `@PreAuthorize` em cada método, `BackupAccessTest` |
| `GET /employees/**` | `ADMIN` ou `ACCOUNTANT` (o `EMPLOYEE` deixou de ter acesso a 2026-11-20) |
| `/attendance/**` | `ADMIN` — só por `@PreAuthorize` em cada método, sem matcher no `SecurityConfig`. Exceções do próprio funcionário (`ADMIN` ou `EMPLOYEE`): `/attendance/clock` (picar, menos `/codes`) e `/attendance/me/**` (as suas férias e horas). É lá a **única escrita** do `EMPLOYEE` na assiduidade (2026-11-23): pedir férias (`POST /attendance/me/vacation-requests`, sempre `VACATION`/`PENDING`, perfil da sessão — o DTO nem tem `profileId`) e anular um pedido seu pendente (`DELETE …/{id}`, alheio → `ABS_010`, sem 403) |
| `/auth/me` | qualquer utilizador autenticado |
| Tudo o resto | autenticado (role específica validada por `@PreAuthorize` no controller) |

## Filtros de segurança (ordem relevante)

- **`RateLimitFilter`** — corre antes da autenticação; limita `/auth/login` e `/auth/forgot-password` por IP e por conta (bucket4j + Caffeine, em memória). Ver `docs/environment.md` para os limites.
- **`TokenRevocationFilter`** — corre antes da autenticação Bearer; verifica se o `jti` do token está na tabela `worksite.revoked_token` (hoje sem nenhum caminho de escrita nessa tabela — construído, mas nunca acionado por nenhuma ação de negócio).
- **`CookieJwtFilter`** — lê o cookie `access_token` e injeta-o como header `Authorization` se ainda não existir.
- **Filtro Bearer JWT (OAuth2 Resource Server)** — valida assinatura/expiração e constrói as authorities.
- **`AccountLockFilter`** — corre depois da autenticação. Dois ramos: (1) lê `account_status` do claim `app_metadata` do JWT — nunca é escrito (não há sincronização com o Supabase Auth), por isso nunca dispara; é o ramo morto. (2) compara `iat` do JWT com `profile.last_token_reset_at`, lido da BD a cada pedido — **este é o mecanismo real de corte de sessão**, e é imediato. Desde 2026-09-22, `blockProfile`/`deleteProfile` (`EmployeeServiceImpl`) escrevem `last_token_reset_at = now()` no mesmo `UPDATE` que muda o `account_status` — o mesmo padrão já usado no reset de password. Antes disso, bloquear/eliminar uma conta não cortava sessões já abertas.
- **`ExportRateLimitFilter`** — corre depois da autenticação; limita os exports pesados — `/export` e `/export/zip` do orçamento, o export de um lote, o `/documents/zip` das faturas, o `/attendance/reports/month/export` e o `POST /backups/download` — por utilizador autenticado (não por IP — app interna). Ver `docs/api.md` → "Orçamento de Construção".

## CORS

Configurado via `CorsConfigurationSource` em `SecurityConfig.java`, com as origens permitidas lidas
de `app.security.cors.allowed-origins` (env var `CORS_ALLOWED_ORIGINS`, lista separada por vírgulas)
— deixou de haver domínios hardcoded no código desde 2026-09-22. Sem valor de produção por omissão
de propósito; em produção (desde 2026-10-30) é `https://worksite-vilatro.fly.dev`, no `fly.toml`.
Como o Backoffice é servido pelo próprio backend, na mesma origem, o browser nem chega a fazer
pedidos cross-origin — o CORS só pesa em dev (Vite em `:5173`, API em `:8080`). `allowCredentials(true)` está
ativo, por isso uma origem errada em produção dá a qualquer site acesso à sessão de um utilizador
autenticado — ver `notes/roadmap/pre-deploy-security.md`.

## Modelo de confiança na base de dados

**Só o backend liga à base de dados.** Tudo o resto — Backoffice, scripts, o vault Excel — passa
por ele ou por ficheiros. É esta frase que decide o que se segue.

| Quem | Liga como | A quê | Sujeito a RLS? |
|---|---|---|---|
| `managementapi` (única ligação) | `DB_USER=postgres.<project-ref>` — o role `postgres` do Supabase, pelo pooler em modo transaction (`:6543`) | schemas `worksite`, `settings`, `tasks`, `attendance` | não — `postgres` ignora RLS |
| `managementapi` → Storage e Auth | `SUPABASE_SERVICE_ROLE_KEY` (REST, via OkHttp) | buckets `documents`, `media`; `auth.users` | n/a (chave de serviço, ignora RLS) |
| Supabase (Auth, Storage, PostgREST) | `service_role` | os seus próprios schemas; em `worksite`/`settings` tem `GRANT ALL` da `V8` | n/a |
| Browser, `anon`/`authenticated` via PostgREST | — | **nada**: `worksite` não está nos schemas expostos pela API do Supabase, e desde a `V37` nem `USAGE` no schema têm | — |

**Não há Row Level Security, de propósito.** RLS serve para quando um cliente liga à base de dados
com a identidade do utilizador final (o padrão Supabase: browser → PostgREST → `authenticated` +
`auth.uid()`). Aqui nenhum utilizador final chega à base de dados: o backend liga como `postgres`,
que a ignora, e decide quem vê o quê em Java — `@PreAuthorize` nos controllers e as verificações
de ownership nos services ([[skill-permissions-and-auth]]). Uma policy não seria lida por
ninguém e daria a sensação errada de que existe uma segunda linha de defesa. Se um dia um cliente
ligar diretamente (uma app móvel via PostgREST, por exemplo), isto muda: expor o schema, dar
grants a `authenticated` **e** escrever policies — as três coisas juntas, ou nenhuma.

O que a `V37` tirou, e porquê:

- `USAGE` em `worksite` a `anon` e `authenticated` (`V8`): era inerte — nunca houve tabela
  concedida a esses roles nem o schema exposto — mas sugeria um caminho de acesso que não existe.
- O role `worksite_expenses_ro` (`V30`): servia o `worksite-expenses`, um frontend de consulta que
  lia a base de dados sem passar pelo backend. Foi descartado a 2026-09-06 e o role ficou em
  produção com `LOGIN` e a password em texto claro no `.env.local` desse repo. A `V37` revoga tudo
  e tenta o `DROP`; se falhar, avisa e o role fica sem qualquer acesso. **Foi o que aconteceu na
  base de dados real a 2026-09-19**: `permission denied to drop objects` — no Supabase o `postgres`
  não é superuser, e `DROP OWNED BY` exige ser membro do role (foi criado à mão antes da `V30`, não
  pela migração). O role existe, sem `USAGE`, sem `SELECT`, sem `CONNECT`. Para o apagar de vez, no
  SQL editor: `GRANT worksite_expenses_ro TO postgres; DROP OWNED BY worksite_expenses_ro; DROP ROLE
  worksite_expenses_ro;` — ou Database → Roles no dashboard, se o `GRANT` também for recusado.

Os grants a `service_role` (`V8`) ficam: são do próprio Supabase para as suas APIs, não um
cliente nosso — e é com essa chave que o backend fala com o Storage e o Auth.

`SecurityConfig` deixou de ter, na mesma passagem, os matchers herdados sem controller
(`GET /open/**`, `POST /open/leads`, `POST /assets`, `POST /banners`, e os `/api/auth/*` — nenhum
controller tem prefixo `/api`). A tabela acima é a superfície real.

## Bucket `documents` — privado, por fora do código

Nenhum caminho do código (faturas, comprovativos) usa `getPublicUrl()` — só `SignedUrlService`
(TTL de 3600s). Mas se o bucket `documents` estiver marcado como **público** na dashboard do
Supabase, isso não se vê no código nenhum: `SupabaseProperties` não guarda essa flag, é uma
configuração só do lado do Supabase. **Confirmar manualmente antes de produção** (Storage →
`documents` → toggle "Public" desligado), e voltar a confirmar sempre que o bucket for recriado —
não há teste automatizado que apanhe uma regressão aqui. Checklist completa em
`notes/verificacao-browser-pendente.md` §19.

## Segredos em repouso — password SMTP

A password de `settings.email_providers` é a única credencial que a app guarda na sua própria
base de dados (o resto é do Supabase). Cifrada em repouso desde a `V34`:

- **AES-256-GCM**, IV de 12 bytes aleatório por valor, tag de 128 bits. Valor no formato
  `gcm:<base64 iv>:<base64 ct+tag>` na coluna `password` (`text`).
- `util/SecretCipher` + `model/converters/EncryptedStringConverter` (`@Convert` no campo) —
  cifra/decifra transparente; `EmailService` e `EmailProviderService` não sabem que existe.
- A API **nunca** devolve a password (o mapper só expõe `hasPassword`); a cifra fecha a exposição
  por acesso direto à base de dados.
- Chave em `APP_EMAIL_CRYPTO_KEY` (base64 de 32 bytes). **Obrigatória** — sem ela o backend não
  arranca. Gerar: `openssl rand -base64 32`.
- Um valor sem prefixo `gcm:` é lido como texto em claro legado; `EmailProviderPasswordReEncryptRunner`
  re-cifra-o no arranque.

O procedimento para **rodar a chave** (com `APP_EMAIL_CRYPTO_KEY_PREVIOUS` como rede durante a troca)
está em [[operations]] — é operação, não desenho.

## Localização dos trabalhadores (RGPD) — picagem por localização

Desde a `V57` (2026-12-03) um trabalhador pode picar pelo GPS do telemóvel. É dado de localização de
uma pessoa, por isso o desenho é de minimização ([[../notes/roadmap/picagem-por-localizacao]]):

- **Lê-se uma vez, no toque.** O `/picar` só pede a posição quando o trabalhador carrega no botão.
  Nunca em background, nunca entre picagens. Não há tabela de rastos.
- **O que se guarda**: na própria picagem (`attendance.time_entry`), latitude/longitude, a precisão que
  o GPS declarou e a distância ao centro da obra. Só nas picagens por localização, e só as que
  passam: uma tentativa fora do raio não grava nada, nem avisa ninguém. O preview não guarda.
- **Quem vê**: o `ADMIN` (lista de picagens) e o próprio (`/attendance/clock/me/today`). O `EMPLOYEE`
  nunca recebe coordenadas de obras: o preview devolve nome, distância e raio.
- **Imutável**: uma correção do admin não mexe na evidência, e ela não entra na `time_entry_revision`.
- **A posição vai no corpo de um `POST`**, nunca num URL, para não ficar nos logs de acesso.
- **O backend não confia no cliente**: o `POST /gps` recalcula a distância e confere a precisão. Uma
  posição falsificada (apps de "fake GPS", DevTools) não se deteta no browser. A guarda que fica
  é o admin poder ver o ponto exato.
- Os trabalhadores são informados no ecrã ("a sua posição só é lida agora…"). Avisá-los por escrito,
  fora da app, fica ao critério da empresa.

## Outros detalhes

- Sessão **stateless**; **CSRF desativado** (esperado numa API pura consumida por SPA/JWT).
- Existe um bean `BCryptPasswordEncoder`, usado apenas para casos locais/legados — a autenticação principal é delegada ao Supabase.
- Erros de autenticação (401/403) são tratados de forma centralizada no Backoffice pela instância `api.ts` (redirect automático para `/login` em 401 após tentativa de refresh, notificação em 403/500).

## Relacionado

- [[architecture.md]] — Visão geral do sistema
- [[database.md]] — `worksite.profile`, `worksite.revoked_token`
- [[backend-conventions]] — Convenções e armadilhas do backend
- [[skills/references/design/backoffice-app-shell-and-auth]] — Fluxo de autenticação no Backoffice (rotas, guards, `AuthContext`)
- [[operations]] — backup/restore, migração má, rotação de chave
