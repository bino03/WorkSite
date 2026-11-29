# 🛠️ Operações

O que se faz à volta da app quando ela já está a correr: o que é "produção", como se guarda e se
repõe uma cópia, como se tiram as faturas por enviar à contabilidade, o que fazer a uma migração
que correu mal, e a rotação da chave de cifra.
Nada disto vive no código — é o que se perde quando só se lê o repo.

## O que é "produção"

**A app está online desde 2026-10-30: `https://worksite-vilatro.fly.dev`.** Uma máquina Fly.io
(organização `vilatro`, 1 GB, Londres) serve o Backoffice e a API na mesma origem, ligada ao
**projeto Supabase real** (Postgres + Auth + Storage). Como está montada: "Como está montado",
abaixo. Como se atualiza: "Atualizar a app", abaixo.

O desenvolvimento continua local — backend em `:8080`, Backoffice em `:5173` — **mas com o mesmo
`.env`, ou seja, contra a mesma base de dados de produção**: não há base de dados de
desenvolvimento ([[environment]]).

Consequências que se pagam caro por não se saberem:

- **Tudo o que arranca o backend local toca a base de dados real** — a mesma que a app online usa: `spring-boot:run`,
  `-Dtest=ManagementApiApplicationTests` (a única classe que levanta o contexto — desde 2026-09-19
  fora do `./mvnw test` por defeito) e, com o devtools ligado, o próprio `mvn compile` — uma
  migração Flyway nova aplica-se no primeiro restart. Ver [[commands]] → "Testes".
- Não há ambiente de staging. As obras marcadas `is_test` (`enterprises.is_test`, `V23`) são o
  substituto: existem só para experimentar e os relatórios/exportações sabem excluí-las.
- Quem liga a quê: o backend liga ao Postgres como `postgres.<project-ref>` (o role `postgres`
  do Supabase, via pooler em modo transaction, porta `6543`) e ao Storage/Auth com a
  **service role key**. Ninguém mais liga à base de dados — ver [[security]].
- O vault Excel da Vilatro é uma **salvaguarda paralela dos dados de negócio** (obras,
  orçamentos, faturas, pagamentos — [[excel-parity]] §9), mas não de utilizadores, tarefas,
  notificações nem definições. Uma cópia de segurança a sério é a que está abaixo.

## Atualizar a app (branches e deploy)

**O `master` é o que está online.** Cada push para o `master` que toque `management/**` ou o
workflow faz deploy sozinho (`.github/workflows/fly-deploy.yml`). Por isso, desde 2026-10-30:

- **Todo o trabalho vai para a branch `dev`**, nunca diretamente para o `master` — commits e pushes
  à vontade lá, a app online não muda. Docs e `notes/` também.
- **Pôr online = merge do `dev` para o `master` + push**, só quando o utilizador o pedir:

  ```powershell
  git checkout master
  git merge dev
  git push            # → deploy
  git checkout dev    # voltar a trabalhar
  ```

  Merge só de docs não reconstrói a app (o workflow só olha para `management/**`).
- **Antes do merge**: testes a passar e `npx tsc -b` sem erros novos ([[commands]]); se houver
  migração nova, backup primeiro (abaixo, "Cópia de segurança").
- **O deploy demora 5–10 min e a app fica ~1–2 min em baixo** enquanto o Spring arranca (uma só
  máquina) — fazer o merge fora das horas de uso. Acompanhar em GitHub → Actions → "Deploy Fly.io",
  ou `fly logs -a worksite-vilatro`.
- **Se o deploy falhar** (build partido, app que não passa o health check), a versão anterior
  continua a correr; o erro está no run vermelho.
- **Mudar um segredo** (password da BD, chaves do Supabase): editar o secret `FLY_APP_SECRETS` no
  GitHub e correr o workflow à mão (Actions → Deploy Fly.io → Run workflow). Um push não chega se o
  secret não mudou antes. Um *Re-run* de um run antigo volta a correr **o commit antigo** — para
  apanhar o último commit, é sempre "Run workflow".

**A branch separa o código, não os dados.** O backend local e a app online usam a mesma base de
dados, por isso:

- O que se cria ou apaga a testar localmente aparece logo online — testar dentro de obras `is_test`.
- **Uma migração Flyway nova aplica-se à base de dados de produção no primeiro arranque local**, antes
  do merge. Uma migração aditiva (coluna ou tabela nova) não faz mal à app online. Uma destrutiva
  (renomear/apagar coluna, mudar tipo) **parte a app online** até ao deploy — nesse caso, fazer o
  merge e o deploy logo a seguir a arrancar localmente, ou partir a migração em duas (acrescentar
  agora, apagar num deploy seguinte).
- A saída para isto é um segundo projeto Supabase só para desenvolvimento, apontado no `.env`
  local. Não existe — fica por decidir.

## Deploy — o que mudou ao deixar de correr localmente

Até 2026-10-30, "produção" era o mesmo Postgres/Auth/Storage reais com o backend a correr na
máquina de quem usava a app. Passar a correr num serviço a sério mudou um conjunto concreto de
coisas — nenhuma delas código por escrever, decisões e configuração. Levantado e testado a 2026-09-22 (roadmap completo em
`notes/roadmap/pre-deploy-security.md`, já implementado e testado o que dava para testar sem essa
hospedagem decidida).

### A decisão que destrava o resto: onde o backend vai correr

Sem isto decidido, quatro coisas ficam por afinar — todas configuráveis já, nenhuma tem valor de
produção hardcoded no código de propósito:

| Depende da hospedagem | Onde se define | Nota |
|---|---|---|
| Domínio real do Backoffice | `CORS_ALLOWED_ORIGINS`, `COOKIE_DOMAIN`, `APP_FRONTEND_URL` | Sem isto os links de convite/recuperação apontam para `localhost` e o CORS recusa o Backoffice real |
| Há proxy/load balancer a terminar TLS na frente? | `server.forward-headers-strategy=native` em `application.yml` (não existe hoje) | Sem isto, `request.isSecure()` nunca vê `true` mesmo com HTTPS real a montante, e o header HSTS (já ativo por omissão no Spring Security) nunca sai |
| Uma instância só, ou várias a escalar horizontalmente? | — | `RateLimitFilter` e `ExportRateLimitFilter` guardam o estado em **memória** (bucket4j + Caffeine). Com várias réplicas, cada uma tem o seu próprio contador — o limite efetivo multiplica-se pelo nº de réplicas. Não é um bug; se escalar, isto passa a exigir estado partilhado (Redis) ou mover o rate limiting para o proxy |
| Mesmo projeto Supabase de hoje, ou um novo? | `DB_URL`, `SUPABASE_*` no `.env` | Mesmo projeto → migrações `V1`–`V38` já aplicadas, nada a fazer. Projeto novo → o Flyway aplica tudo de raiz no primeiro arranque (confirmar no log) |

**O backend não pode ficar num domínio à parte do Backoffice** (ex. Backoffice em `worksite.pt` e
API no subdomínio genérico da hospedagem, tipo `algo.onrender.com`). `CookieUtil.java` fixa
`sameSite("Lax")` nos três cookies (`access_token`, `refresh_token`, limpeza) — um cookie `Lax`
**não viaja em pedidos cross-site feitos por `fetch`/XHR** (só em navegação de topo), e é assim que
o Axios do Backoffice fala com a API. `SameSite` compara o domínio registável (eTLD+1), não a
origem exata, por isso dois subdomínios do mesmo domínio contam como "same-site" e o cookie viaja
na mesma. Ou seja: só é preciso **um** domínio comprado — o backend fica num subdomínio dele (ex.
`api.worksite.pt` a apontar por CNAME para o serviço da hospedagem), nunca no domínio "de fábrica"
da plataforma. `COOKIE_DOMAIN` tem de ser o domínio pai partilhado (ex. `.worksite.pt`) para o
cookie posto pela API em `api.worksite.pt` ser lido também pelo Backoffice em `app.worksite.pt`/
`worksite.pt`.

#### E sem comprar domínio? (levantado a 2026-10-28)

Mudar o nome dentro do domínio da plataforma é grátis (`worksite-vilatro.vercel.app`,
`.pages.dev`, `.onrender.com`), mas **não resolve o cookie**: `vercel.app`, `pages.dev` e
`onrender.com` estão na Public Suffix List, por isso cada subdomínio conta como um site próprio —
até `a.vercel.app` e `b.vercel.app` são cross-site entre si. Backoffice e API em dois desses
endereços = o cookie `Lax` não viaja no Axios, o login parece funcionar e tudo a seguir dá `401`.

Sem domínio, a única saída é o browser ver **uma só origem** para a app e para a API:

1. **O backend serve o frontend** — o `vite build` vai para os estáticos do Spring Boot e tudo
   corre num serviço só (ex. `worksite.onrender.com`). Sem CORS, sem problema de cookie, um
   alojamento a menos. Exige um ajuste no build e um fallback no Spring para as rotas do React
   (senão um refresh numa rota interna dá `404`).
2. **Proxy no frontend** — um rewrite no `vercel.json` de `/api/*` para o backend; o browser só vê
   `worksite.vercel.app`. Mas na Vercel isto implica o plano Pro ($20/mês), pelo mesmo motivo de uso
   comercial descrito abaixo.

**Decidido a 2026-10-29: opção 1, no Fly.io (máquina de 1 GB, Londres), mesmo projeto Supabase.**
Começou por ser o Render Starter ($7, 512 MB), mas medido o arranque não cabe lá — ver "Memória"
abaixo; o passo seguinte do Render era o Standard a $25, o Fly dá 1 GB por ~$6. Ver "Como está
montado". A recomendação seguinte fica para o dia em que se quiser o nome da empresa nos links.

**Recomendado mesmo assim: comprar o domínio** (~10–15 €/ano, valor aproximado por confirmar) —
custa menos que um mês de Vercel Pro, não exige código, e os links dos emails de convite saem com o
nome da empresa. Sem domínio, a opção 1 é a mais simples e deixa o frontend sem custo.

### Como está montado (2026-10-29, online desde 2026-10-30)

Uma app Fly só, `https://worksite-vilatro.fly.dev`, na organização Fly **`vilatro`** (nome
"Vilatro", onde está o cartão — a conta tem também a `personal`, que não se usa), a servir o
Backoffice e a API na mesma origem:

- **`management/Dockerfile`** (contexto `management/`) em três fases: `npx vite build` do Backoffice
  (sem o `tsc -b` do script `build`, que tem erros antigos e partiria a imagem) → copia o `dist/`
  para `src/main/resources/static` e faz `mvn package -DskipTests` → JRE 21. `.dockerignore` deixa de
  fora `.env`, `node_modules`, `target`, logs.
- **`management/fly.toml`**: app `worksite-vilatro`, região `lhr` (o Supabase é `eu-west-1`), 1 GB
  partilhada, sempre ligada (`auto_stop_machines = "off"` — parada, o primeiro pedido esperava o
  arranque), health check `/actuator/health` com 120 s de graça, e as variáveis não-secretas em
  `[env]`: `COOKIE_SECURE=true`, `COOKIE_DOMAIN=localhost` (o valor que o `CookieUtil` trata como "sem
  domínio" → cookie do host exato), `APP_FRONTEND_URL`/`CORS_ALLOWED_ORIGINS` no `fly.dev`. **Mudar o
  nome da app obriga a mudar estes dois URLs.**
- **Segredos** (as do `.env` do backend menos as `COOKIE_*` — [[environment]]) vivem no secret
  `FLY_APP_SECRETS` do repo GitHub e o workflow importa-os no Fly a cada deploy. Nunca no `fly.toml`.
- **`.github/workflows/fly-deploy.yml`**: `flyctl deploy --remote-only` a cada push para o `master` que
  toque `management/**` (commits só de `docs/` não reiniciam a app); se a app não existir, cria-a com
  `--org "$FLY_ORG"` (`vilatro`) — sem terminal, o `apps create` não pode perguntar a organização e
  falha com `org slug must be specified`.
  Secrets do repo GitHub: `FLY_API_TOKEN` (token de **organização**, criado na `vilatro` — um token
  de organização só vê a sua; com outra dá `organization … not found`), `FLY_APP_SECRETS` e,
  opcional, `VITE_GOOGLE_MAPS_API_KEY` (vai como build arg).
- **`flyctl` na máquina de dev**: a 2026-10-29 o Smart App Control do Windows bloqueou o
  `flyctl.exe` (não desligar — no Windows 11 Home é irreversível); a 2026-10-30 `fly auth login`,
  `fly orgs list` e `fly tokens create org` correram no PowerShell. Serve para ver (`fly logs`,
  `fly status`), não é preciso para fazer deploy — esse é sempre pelo workflow. Uma organização
  criada depois do `fly auth login` só aparece no CLI depois de `fly auth logout` + login de novo.
- **`SpaController`** reencaminha as rotas do React (`/login`, `/backoffice/**`, `/team/**`, …) para o
  `index.html`. Nenhuma colide com a API. **Uma rota de topo nova no `main.tsx` tem de entrar aqui e
  em `SecurityConfig.SPA_PATHS`**, senão um refresh nela dá `401`.
- **`SecurityConfig`** tem duas cadeias: `spaSecurity` (`@Order(1)`, só `SPA_PATHS`, público, CSP que
  deixa a página carregar scripts/estilos `'self'`, imagens e PDFs do Supabase e o Google Maps) e a da
  API de sempre (`@Order(2)`, `default-src 'none'`).
- `application.yml`: `server.port: ${PORT:8080}`, `forward-headers-strategy: native`, Tomcat com 20
  threads (`TOMCAT_MAX_THREADS`).
- Localmente nada muda: sem `static/` copiado as rotas do React dão `404` em `:8080` e o Vite em
  `:5173` continua a ser o caminho.

**Confirmado no primeiro deploy (2026-10-30)**: a imagem constrói nos builders do Fly; o arranque
cabe nos 120 s de graça; `/` dá 200, `/actuator/health` dá `UP`, e a resposta traz
`Strict-Transport-Security` — o Tomcat confia no `X-Forwarded-Proto` do proxy do Fly.
**Ainda por confirmar**: login e cookies sobre HTTPS real, refresh nas rotas do React, a CSP com o
mapa e os PDFs, e o pico de memória nas Metrics do Fly (`notes/verificacao-browser-pendente.md` §51). O `RateLimitFilter` confia no primeiro
`X-Forwarded-For`, que um cliente pode forjar atrás do proxy — aceitável para uma app interna, mas o
limite por IP do login fica contornável.

### Memória (medido a 2026-10-29)

Com `-XX:MaxRAM=512m` a simular a máquina: heap a 50% (256 MB) e a 60% (307 MB) → `OutOfMemoryError`
**a meio do arranque**. Sem teto, a heap sobe a **~516 MB durante ~30 s** e assenta em **~140 MB**.
A causa é o Hibernate a preparar as 74 `@Query` dos repositórios no arranque: o parser HQL (ANTLR)
gera montanhas de lixo temporário e guarda uma cache de ~60 MB (`ATNConfig`) para sempre. O grosso
vem do `ConstructionInvoiceRepository` (21 queries, 23 `CASE`/`COALESCE`). Fora da heap: metaspace
~108 MB, code cache ~17 MB, ~26 threads, mais a memória nativa do OpenCV.

- **1 GB, heap a 40%** (`JAVA_TOOL_OPTIONS` no `Dockerfile`, desde 2026-11-03; antes era 60%). Prefere-se
  memória a velocidade, por decisão do utilizador. Medido no Windows, com a mesma JVM e opções, app parada:

  | | Heap 60%, C2 | Heap 40%, só C1 |
  |---|---|---|
  | Memória do processo, parado | 872 MB | 474 MB |
  | Pico no arranque | 965 MB | 620 MB |
  | Arranque | 35 s | 47–61 s |
  | Leitura pesada de QR (FT S26/224), processo só com o leitor | 451 MB, 2,2 s | 341 MB, 4,1 s |

  A heap não precisa dos 516 MB que atinge sem teto: arranca com 400 MB, e ocupa ~200 MB depois disso. As opções
  `MinHeapFreeRatio`/`MaxHeapFreeRatio` fazem-na devolver memória e o `TieredStopAtLevel=1` tira o compilador C2
  (app mais lenta em CPU). O `grace_period` do `fly.toml` subiu para 180 s por causa do arranque. Linux pode dar valores
  um pouco diferentes. **Online (deploy de 2026-11-03)**: arranque de **~160 s**, contra ~52 s antes, muito perto do
  `grace_period`; se passar dos 180 s, o deploy pode falhar. A memória online está por medir, e os Backups (geram livros
  Excel na heap) também.
- **Leitura de QR** (`AtInvoiceQrService`): páginas em cinzento, nenhuma guardada entre passagens, a WeChat tenta
  primeiro a 200 DPI e o OpenCV usa uma thread. Teto de 15 milhões de píxeis por página: os talões compridos (1200×8463
  pontos) davam 175 milhões a 300 DPI e esgotavam a heap. Contra 225 faturas do vault Vilatro, sem erros de memória com
  400 MB de heap: 208 lidas, contra 207 com o código anterior (ganhou 3, perdeu `1 2600/000318` e `FR 2026A24/1681`, que
  ficam para preenchimento manual).
- Opções em comum: `SerialGC`, tetos ao metaspace
  e code cache, `ExitOnOutOfMemoryError`).
- **`HeavyWorkGate`**: leitura de QR, miniaturas e import/export de Excel correm uma de cada vez
  (`ReentrantLock` justo, reentrante, desiste do portão ao fim de 5 min). Fica de fora o `writeZip`,
  que é streaming e pode durar minutos.
- **Margem curta (2026-11-03)**: o limite real é o da VM, não o da heap. O kernel matou o Java com `anon-rss`
  de ~886 MB (`Out of memory: Killed process`, exit 137), sem passar pelo `ExitOnOutOfMemoryError`, porque a heap
  não chegou a esgotar-se. O utilizador vê um **502** do proxy do Fly, e essa máquina fica ~1 min a reiniciar. Este
  502 não vem do `GlobalExceptionHandler`. Confirma-se com `fly machines list --json` (`oom_killed`) e `fly logs`.
- **Alternativa testada e não adotada**: `spring.data.jpa.repositories.bootstrap-mode=lazy` arranca
  com ~51 MB — mas só adia o pico para o primeiro pedido que use cada repositório, e um erro numa
  query deixa de aparecer no arranque. Só faria sentido para voltar a 512 MB, e aí reescrever as
  queries pesadas em SQL nativo (sem parser HQL) seria a correção a sério.

### Opções de hospedagem pesquisadas (2026-09-23)

> **Histórico** — o levantamento que levou à decisão. Escolhido: Fly.io, 1 GB, backend a servir o
> Backoffice (sem hospedagem de frontend à parte) — ver "Decidido a 2026-10-29" acima. Os preços
> abaixo são os de 2026-09-23 e o Fly cobra hoje ~$6/mês pela máquina de 1 GB.

**Backend** (precisa de correr um processo Java persistente — não serve nada serverless tipo
funções Vercel):

| Serviço | Grátis? | Preço pago | Nota |
|---|---|---|---|
| Render | Sim, mas adormece ao fim de 15min sem tráfego (~1min a acordar) | $7/mês (sempre ativo) | Mais simples de configurar (liga ao repo, deploy automático) |
| Railway | Só $5 de crédito único ao criar conta, sem grátis permanente | Hobby $5/mês + consumo acima disso (tipicamente $5-10/mês total) | Boa DX, ligeiramente mais caro no total que o Render |
| Fly.io | Trial inicial, depois pay-as-you-go | Máquina mínima (256MB) ≈ $2/mês, cresce com CPU/RAM/rede | Mais barato, mas exige mais configuração manual (Dockerfile, `fly.toml`, CLI) |

Qualquer um serve para uma única instância (ver tabela acima — o rate limiting em memória exige
isso de qualquer forma).

**Frontend** (só ficheiros estáticos do `vite build` — qualquer hospedagem de sites estáticos serve):

- **Vercel Hobby (grátis) não pode ser usado aqui.** Os termos do Vercel definem uso comercial
  como incluindo explicitamente **"o projeto pertencer a uma LLC ou outra entidade comercial"** —
  o Worksite pertence à empresa, cai diretamente nessa categoria, não é zona cinzenta. A violação
  não é só uma questão de faturação: a consequência documentada é **suspensão da conta/projeto**,
  o que para uma ferramenta interna de uso diário é um risco real, não hipotético. Usar Vercel
  implica o plano **Pro, $20/mês**.
- Alternativa sem essa cláusula e sem custo: **Cloudflare Pages** (tier gratuito utilizável
  comercialmente) — e se o domínio também for comprado na Cloudflare, fica tudo (registo, DNS,
  frontend) no mesmo sítio.

**Domínio** — ao registar via um agente do DNS.pt (ex. OVHcloud) ou noutro registrador, o NIF
entra em dois sítios com propósitos diferentes: no registo do domínio é o **titular legal**
(para `.pt` a DNS.pt exige NIF/NIPC válido; para `.com` não é obrigatório mas convém preencher
para o domínio ficar em nome da empresa); na hospedagem (Vercel/Render/Railway/Cloudflare) é só
para a **fatura** (billing/tax info nas settings de conta), sem relação com a titularidade de nada.

### Variáveis de produção (preenchidas a 2026-10-30)

Os defaults do `application.yml` são de dev — ver [[environment]] para a lista completa. Em produção:

```
# management/fly.toml → [env] (não são segredos)
COOKIE_SECURE=true
COOKIE_DOMAIN=localhost                      # = "sem Domain" → cookie do host exato
CORS_ALLOWED_ORIGINS=https://worksite-vilatro.fly.dev
APP_FRONTEND_URL=https://worksite-vilatro.fly.dev

# secret FLY_APP_SECRETS do GitHub → importado no Fly a cada deploy
DB_URL, DB_USER, DB_PASS, SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, SUPABASE_ANON_KEY,
SUPABASE_JWT_SECRET, APP_EMAIL_CRYPTO_KEY
```

Com um domínio comprado, mudam os três URLs no `fly.toml` e o `COOKIE_DOMAIN` — ver "A decisão que
destrava o resto", acima.

O histórico do git já foi confirmado limpo (nenhum `.env` alguma vez commitado, `.gitignore` cobre
`.env`/`.env.local`/`.env.*`) — 2026-09-22.

### Verificado a 2026-09-22, antes de haver hospedagem

- **`GET /actuator/health` dava 404** — o `pom.xml` dependia de `spring-boot-actuator` (só o
  núcleo) em vez de `spring-boot-starter-actuator` (traz a auto-configuração que regista o
  endpoint). Corrigido; confirmado ao vivo: `200 {"status":"UP"}`. Quase toda a hospedagem exige um
  health-check real — sem isto, o deploy falhava logo à primeira verificação da plataforma.
- **Bucket `documents` do Supabase Storage é privado** — confirmado de forma definitiva pela
  própria API de Storage (`GET /storage/v1/bucket/documents` com a service role key →
  `"public": false`), não só por inferência do comportamento do endpoint público.
- **Headers de segurança HTTP** — `X-Frame-Options`, `X-Content-Type-Options` e CSP confirmados
  por `curl -I` contra o backend real; HSTS já ativo por omissão (só visível sobre HTTPS real).
- **Rate limiting** (login, forgot-password, exportações do orçamento) testado ao vivo com JWT
  real — ver `notes/verificacao-browser-pendente.md` §19.

### O que estava à espera da hospedagem (estado a 2026-10-30)

- **CORS** — deixou de pesar: o Backoffice e a API estão na mesma origem, por isso o browser não faz
  pedidos cross-origin. `CORS_ALLOWED_ORIGINS` fica com o `fly.dev` por segurança.
- **`server.forward-headers-strategy: native`** — ✅ confirmado: o HSTS sai sobre o HTTPS do Fly.
- **Login e cookies sobre HTTPS real** — por verificar no browser (§51).
- **Comportamento sob carga concorrente** do `/export/zip` (streaming de documentos) — por fazer;
  `ab`/`hey` concorrente contra a app online, a olhar para as Metrics do Fly. Com a máquina de 1 GB
  e o `HeavyWorkGate`, o risco é menor do que quando isto foi escrito, mas não foi medido.
- Um **provedor SMTP real** configurado em *Definições → Provedores de email* — por fazer; sem ele
  não há convites de funcionários nem recuperação de password.

## Limites do plano Free da Supabase (pesquisado a 2026-11-13)

O projeto está no plano **Free**. O Pro custa 25 $/mês — a pergunta "tenho de pagar?" já foi feita
uma vez; a resposta e o plano B estão aqui.

**Os limites que contam** (Dashboard → *Organization → Usage*; o ciclo de faturação começa **dia 8**):

| | Free | Nota |
|---|---|---|
| Egress não-cached | 5 GB/mês | tudo o que **sai** da Supabase: queries do backend (Fly **e** local, a BD é partilhada), downloads do Storage, `pg_dump` |
| Egress cached | 5 GB/mês | só ficheiros do Storage servidos pela CDN em cache; quota separada |
| Tamanho da BD | 500 MB | acumulado, não reinicia no ciclo |
| File storage | 1 GB | acumulado — **é o que vai bater primeiro** (PDFs das faturas) |

**Ao exceder no Free**: não há cobrança. Vem um email e um período de tolerância (duração não
documentada oficialmente); se continuar acima, a API responde **HTTP 402** até o ciclo reiniciar ou
haver upgrade. Os dados não se apagam. O medidor do dashboard pode atrasar ~1 h.

**Medido a 2026-11-13** (5 dias de ciclo): egress 0,25 GB (projeção ~1,4–1,5 GB/mês, ~30 %),
BD 35 MB, storage 0,14 GB, 4 MAU. Folga larga em tudo.

### Plano B quando o storage se aproximar de 1 GB — não pagar o Pro

Decisão: **tirar só os ficheiros** da Supabase; BD e Auth ficam no Free (folga enorme). Pagar 25 $/mês
só por storage não compensa. Gatilho para agir: storage a passar ~700 MB.

| Serviço | Grátis | Egress | |
|---|---|---|---|
| **Cloudflare R2** | 10 GB | ilimitado grátis | **a escolha** — S3-compatível; depois ~0,015 $/GB/mês |
| Backblaze B2 | 10 GB | grátis até 3× o armazenado | S3-compatível |
| Tigris (Fly.io) | 5 GB | grátis | no mesmo sítio que a app, mas menos espaço |

(Números de sites comparativos em 2026 — confirmar nas páginas oficiais antes de migrar.)

**Âmbito da migração**: todo o acesso a ficheiros passa por
`integrations/supabase/SupabaseStorageService.java` e `SignedUrlService.java` — reescrever com o AWS
SDK S3 (serve R2 e B2), mudar variáveis de ambiente, copiar os ficheiros (os scripts
`backup-storage.mjs`/`restore-storage.mjs` abaixo são o ponto de partida). A BD guarda
`bucket + key`, nunca URLs — **não há migração de dados**. Sair da Supabase de vez obrigaria também
a trocar a autenticação (`SupabaseAuthClient.java`) e o Postgres (Neon, Fly Postgres) — muito mais
trabalho, não compensa com estes números.

## Cópia de segurança

### O que há para guardar

| O quê | Onde vive | Quem o gere | Como se guarda |
|---|---|---|---|
| Tabelas da app | schemas `worksite`, `settings`, `tasks`, `attendance` | Flyway (`V1`…) | `pg_dump` (abaixo) |
| Utilizadores de autenticação | `auth.users` | Supabase | `pg_dump` do schema `auth`, ou os backups do Supabase |
| Ficheiros de faturas, miniaturas e provas de pagamento | bucket `documents` | Storage | `scripts/backup-storage.mjs` |
| Banners, fotos e vídeos das obras | bucket `media` | Storage | `scripts/backup-storage.mjs --bucket media` |
| Metadados dos ficheiros | `storage.objects` | Supabase | reconstrói-se ao fazer o restore do bucket |

`profile.auth_user_id` aponta para `auth.users` (`V9`), por isso um restore só dos nossos schemas
deixa os perfis a apontar para utilizadores que podem não existir — ver "Repor" abaixo. O bucket
`private` já não é referenciado por nenhuma tabela desde a `V35` (as fotos de perfil saíram).

### Base de dados — `pg_dump`

> ⚠️ **`pg_dump` por testar nesta máquina.** O PostgreSQL 17 já está instalado
> (`C:\Program Files\PostgreSQL\17\bin`, fora do `PATH`), e o `psql` dali liga à BD real pelo
> session pooler `5432` com o `DB_USER`/`DB_PASS` do `.env` (usado a 2026-11-10 para a auditoria
> de NIFs). O comando abaixo é o padrão para Supabase; confirmar na primeira execução real e
> apagar este aviso.

Ligar pelo **session pooler (porta `5432`)** ou pela ligação direta — nunca pelo pooler em modo
transaction (`6543`) que o backend usa: o `pg_dump` precisa de uma sessão estável e de prepared
statements, que esse modo não suporta. Host e utilizador são os mesmos do `DB_URL`/`DB_USER`.

```bash
cd management/managementapi
mkdir -p backups/db

pg_dump "postgresql://postgres.<project-ref>:<DB_PASS>@<pooler-host>:5432/postgres?sslmode=require" \
  --format=custom --no-owner --no-privileges \
  --schema=worksite --schema=settings --schema=tasks \
  --file="backups/db/worksite-$(date +%F).dump"

# Utilizadores de autenticação, à parte (só dados — o schema é do Supabase)
pg_dump "postgresql://postgres.<project-ref>:<DB_PASS>@<pooler-host>:5432/postgres?sslmode=require" \
  --format=custom --data-only --schema=auth \
  --file="backups/db/auth-$(date +%F).dump"
```

- `--no-owner --no-privileges`: os roles do Supabase não existem fora dele, e as permissões que
  interessam estão nas migrações (`V8`, `V37`) — o restore volta a passá-las.
- `--format=custom` permite repor uma tabela só (`pg_restore --table=`), o que é o caso comum.
- A tabela `worksite.flyway_schema_history` vai no dump. É de propósito: um restore repõe o
  schema **e** o registo de que migrações lá estão, coerentes um com o outro.
- `backups/` está no `.gitignore` do backend. Um dump contém dados reais (NIFs, emails, passwords
  SMTP cifradas) — guardar fora do repo e fora de pastas sincronizadas com terceiros.

O Supabase faz os seus próprios backups diários no plano Pro (Dashboard → *Database → Backups*).
Ver lá qual é o plano deste projeto; no plano Free não há nenhum, e este procedimento é a única
cópia.

### Storage — `scripts/backup-storage.mjs`

Testado a 2026-09-19: 460 ficheiros, 82,8 MB, tamanhos conferidos contra o `manifest.json`.

```bash
cd management/managementapi
node scripts/backup-storage.mjs                 # bucket documents
node scripts/backup-storage.mjs --all           # todos os buckets
node scripts/backup-storage.mjs --out D:\cópias # outra pasta destino
```

Fica em `backups/storage/<data-hora>/<bucket>/<chave>` — a chave do Storage vira caminho no
disco, sem renomear nada, e ao lado um `manifest.json` com bucket, chave, tamanho e `updated_at`
de cada objeto. Precisa de `SUPABASE_URL` e `SUPABASE_SERVICE_ROLE_KEY` no `.env` e de Node 18+;
não tem dependências. Só lê.

### Quando

Antes de qualquer coisa que não se desfaz com um `git revert`:

- uma migração Flyway nova entrar (ou seja, **antes** do primeiro `mvn compile` com o ficheiro
  em `src/main/resources/db/migration/` — o devtools aplica-a nesse momento);
- os scripts de purga (`scripts/purge-*.mjs`, `purge-*.sql`);
- uma importação em massa do Excel com `dryRun=false` ([[excel-parity]] §9);
- uma rotação de chave (abaixo);
- e, sem motivo, de tempos a tempos — os ficheiros de faturas só existem no bucket.

## Descarregar as faturas por enviar à contabilidade

Para entregar à contabilidade o que ainda lá não chegou, sem abrir fatura a fatura na app.
Corrido pela primeira vez a 2026-10-12: 103 faturas, 125 ficheiros, 30,6 MB, 11 pastas.

```bash
cd management/managementapi
npm i --prefix scripts --no-save --no-package-lock pg   # uma vez

node scripts/download-unsent-invoices.mjs --out "C:\Users\<eu>\Desktop\Por enviar"
node scripts/download-unsent-invoices.mjs --out <pasta> --per 20
node scripts/download-unsent-invoices.mjs --out <pasta> --skip "Destino Teste Claude"
```

O que entra e como fica arrumado:

- **Entra**: `construction_invoice` com `scope = 'PROJECT'` e `sent_to_accountant = false`, de
  obras que não são `is_test`. Despesas da empresa (`COMPANY`) e quarentena (`UNIDENTIFIED`) ficam
  de fora — o script é das obras.
- **`--skip "<nome da obra>"`** (repetível) tira uma obra pelo nome. Existe por causa de "Destino
  Teste Claude", que é de teste mas não tem `is_test`; marcá-la na app dispensa a flag.
- **Pastas de N faturas, não de N ficheiros** (`--per`, 10 por omissão): `Pasta 01`, `Pasta 02`…
  Uma fatura com vários documentos fica inteira na mesma pasta (`… (1 de 3).pdf`), por isso uma
  pasta pode ter mais ficheiros do que N. Ordem: obra → data → número.
- **Nome do ficheiro**: `<Obra> - <data> - <fornecedor> - <nº>`, com "sem fornecedor"/"sem
  número" quando o campo está vazio na fatura.
- **`lista.csv`** na raiz (`;` e BOM — abre direto no Excel): pasta, obra, fornecedor, número,
  data, total, tipo e ficheiros de cada fatura. No fim, com a pasta `(sem ficheiro)`, as faturas
  por enviar que não têm documento nenhum (`document_status` `MISSING`/`TO_REQUEST`): não há o que
  descarregar, mas continuam a faltar à contabilidade.

Só lê — a leitura corre numa transação `begin read only` … `commit` (nunca um `SET` de sessão,
que vaza pelo pooler: [[../notes/learning]] → 2026-10-12), Storage só com GET. **Não marca nada como
enviado**: isso continua a fazer-se na app, depois de a entrega ter mesmo acontecido. Correr outra
vez para a mesma pasta substitui os ficheiros mas não apaga os de faturas entretanto enviadas;
usar uma pasta nova por entrega.

É o único script de `scripts/` com uma dependência (`pg`), porque é o único que precisa da base
de dados: a lista do que falta enviar não está no Storage. Liga com `DB_URL`/`DB_USER`/`DB_PASS`
do `.env`, pelo mesmo pooler do backend. A pasta destino fica **fora do repo** — são faturas reais.

**Chaves com espaço.** A descarga faz-se pela `storage_key` da base de dados, e 21 dos 125
documentos tinham um espaço na chave onde o objeto no Storage tem `+` — pela chave tal como está
na BD dão `NoSuchKey`. O script tenta a variante com `+` e diz no resumo quantos apanhou assim.
A causa está por investigar (`notes/bugs.md`, 2026-10-12).

## Repor

### Base de dados, no mesmo projeto

Uma tabela só (o caso normal — uma purga que apagou de mais, uma importação que gravou o que
não devia):

```bash
pg_restore --dbname="postgresql://postgres.<project-ref>:<DB_PASS>@<pooler-host>:5432/postgres?sslmode=require" \
  --no-owner --no-privileges --data-only \
  --table=construction_invoice backups/db/worksite-AAAA-MM-DD.dump
```

`--data-only` numa tabela cheia **duplica** as linhas ou falha nas PKs — esvaziar primeiro
(`truncate worksite.construction_invoice cascade` no SQL editor, com atenção ao que o `cascade`
leva atrás: ver `scripts/purge-invoices.sql` passo 1).

O schema inteiro:

```bash
pg_restore --dbname="…:5432/postgres?sslmode=require" \
  --no-owner --no-privileges --clean --if-exists \
  --schema=worksite --schema=settings --schema=tasks \
  backups/db/worksite-AAAA-MM-DD.dump
```

Com o backend **parado**. Depois arrancar: se o dump for anterior às migrações mais recentes, o
Flyway aplica as que faltam por cima — é o comportamento certo, e é por isso que a
`flyway_schema_history` vai no dump.

### Base de dados, num projeto Supabase novo

1. Criar o projeto; pôr `DB_URL`, `DB_USER`, `DB_PASS`, `SUPABASE_*` no `.env`.
2. **Não arrancar o backend ainda** — o Flyway criaria os schemas vazios e o restore chocaria com
   eles.
3. `pg_restore` do dump `auth-*.dump` primeiro (para os `auth_user_id` existirem), depois do
   `worksite-*.dump` inteiro (comando acima, sem `--clean`).
4. Arrancar o backend. Se os utilizadores de autenticação não puderam ser repostos, criá-los no
   Dashboard e ligar cada um ao seu `profile` com
   `scripts/create-profile-for-existing-auth-user.sql`.
5. Repor o Storage (abaixo) — as tabelas já apontam para as chaves certas.

### Storage — `scripts/restore-storage.mjs`

Testado a 2026-09-19 (um ficheiro sob `restore-test/`, verificado e apagado a seguir).

```bash
node scripts/restore-storage.mjs --from backups/storage/2026-09-19T03-18-20            # simulação
node scripts/restore-storage.mjs --from backups/storage/2026-09-19T03-18-20 --yes
node scripts/restore-storage.mjs --from <pasta> --bucket documents --prefix construction-invoices/<enterpriseId>/ --yes
```

Envia cada ficheiro do `manifest.json` para o mesmo bucket e a mesma chave — as tabelas
(`construction_invoice_document.bucket` + `storage_key` + `thumbnail_key`,
`payment.proof_bucket` + `proof_key`, `enterprises_media`) apontam por chave, por isso ela tem de
ficar igual ao byte. Um objeto que já exista é substituído. Se o `.env` apontar para um projeto
diferente do que fez o backup, o script avisa mas continua: é o caso legítimo do restore num
projeto novo. Os buckets têm de existir antes (a app assume-os; criar no Dashboard com os mesmos
nomes, privados).

## Uma migração que correu mal

O Flyway está com `clean-disabled: true` e sem *undo* (`application.yml`). Três casos:

**Falhou a meio.** O DDL do Postgres é transacional, por isso a base de dados ficou como estava;
mas o Flyway grava a tentativa em `worksite.flyway_schema_history` com `success = false` e recusa
arrancar até isso sair. Corrigir o SQL e, no SQL editor:

```sql
delete from worksite.flyway_schema_history where version = '37' and success = false;
```

Arrancar outra vez; a migração corrigida aplica-se.

**Aplicou-se, mas estava errada.** Nunca editar um `V<n>` já aplicado — o checksum deixa de bater
e o backend não arranca. Escrever `V<n+1>` que compensa (`alter table … drop column`, `update …`),
como se fez na `V25` a seguir à `V24`. Se apagou dados, repor a tabela do dump (acima) **antes** da
compensatória, ou o `V<n+1>` corre sobre o buraco.

**Editaste um `V<n>` já aplicado** (checksum mismatch no arranque). Reverter o ficheiro (`git
checkout`). Se a edição tem mesmo de ficar (um comentário, um typo sem efeito), o log diz o
checksum esperado e o novo — atualizar à mão:

```sql
update worksite.flyway_schema_history set checksum = <novo> where version = '<n>';
```

Em qualquer dos casos, o que evita a maioria: **escrever a migração fora de
`src/main/resources/db/migration/`** (ou com o backend parado) até estar revista, porque com o
devtools ligado ela entra no primeiro `mvn compile`; e tirar o dump antes.

## Rodar a chave de cifra da password SMTP

A password de `settings.email_providers` está cifrada com `APP_EMAIL_CRYPTO_KEY` (AES-256-GCM,
detalhe em [[security]] → "Segredos em repouso"). Para trocar a chave sem perder as passwords:

1. `APP_EMAIL_CRYPTO_KEY_PREVIOUS` = a chave atual; `APP_EMAIL_CRYPTO_KEY` = a chave nova
   (`openssl rand -base64 32`).
2. Reiniciar o backend. O `EmailProviderPasswordReEncryptRunner` decifra cada password com a
   chave anterior e re-grava-a cifrada com a nova.
3. Confirmar nos logs (`SMTP: N password(s) ... re-cifradas`) e enviar um email de teste em
   *Definições → Provedores de email*.
4. Remover `APP_EMAIL_CRYPTO_KEY_PREVIOUS` e reiniciar.

Se se perder a chave sem ter a anterior, as passwords não se recuperam — apagar os provedores e
criá-los de novo no Backoffice.

## Relacionado

- `notes/roadmap/pre-deploy-security.md` — o roadmap completo de segurança/performance pré-deploy (3 níveis), com o que já está feito e testado
- [[environment]] — as variáveis que apontam para produção
- [[commands]] — o que arranca o backend (e, com isso, toca a base de dados real)
- [[security]] — quem liga à base de dados com que role; a cifra em repouso
- [[database]] — o schema que o dump guarda; as migrações
- [[excel-parity]] §9 — a salvaguarda paralela no Excel, e a importação em massa
- `management/managementapi/scripts/README.md` — os scripts de purga, o outro lado destes
