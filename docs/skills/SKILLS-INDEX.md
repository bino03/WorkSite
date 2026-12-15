# 🎯 Skills Index

**Master reference for all project skills and implementation guides.**

> ⚠️ **MAINTENANCE RULE**: Every time a new skill is created:
> 1. Add entry below with name, description, and tags
> 2. Create wikilink to the skill file
> 3. Categorize under the right folder (`backend/`, `frontend/`, `process/`) and section
> 4. (sem frontmatter neste vault — atualiza a secção "Last Updated" no fim)
> 5. Commit with message: `docs: add skill-<name>.md to SKILLS-INDEX`
>
> A **skill** is an invocable workflow (`/name`) — a checklist you run to *do* something. A **reference** (below) is a conventions document a skill *reads* while doing its work; it's never invoked on its own and has no `.claude/skills/` entry. Don't confuse the two — see [[skill-create-new-skill]] for the distinction.

---

## 📋 Quick Navigation

- **[[docs/skills/SKILLS-QUICK-REFERENCE.md]]** ⭐ **Fast lookup table** — All skills at a glance
- **[References](#-references-not-invocable)** 📐 — Conventions every code-touching skill should read before writing
- **[Backend Skills](#backend-skills)** — API, database, auth, uploads
- **[Frontend Skills](#frontend-skills)** — React components, forms, errors
- **[Process Skills](#process-skills)** — Meta-workflow and commit conventions
- **[By Topic](#by-topic)** — Organized by concern

---

## 📐 References (not invocable)

These are **not skills** — nothing invokes `/code-best-practices` on its own. Instead, every skill below that produces code or a `.md` file is expected to **read the relevant reference first, then write its output consistent with it** (a skill that writes code applies it to the code; a skill that writes a `.md` doc applies it to that doc). No `.claude/skills/` pointer exists for these — they're only reachable through the skills that cite them. Files live in `docs/skills/references/`.

### [[code-best-practices]]
**General code quality rules shared by every skill — naming, error handling, what to test before committing**

- **File**: `docs/skills/references/code-best-practices.md`
- **Applies to**: Any skill that writes or reviews code — for the frontend, the language-agnostic principles and the checklist; the frontend rules themselves are in [[skill-frontend-design-system]] → "Regras de base" (merged 2026-09-19)
- **Tags**: `#quality` `#conventions` `#backend` `#frontend` `#errors`
- **Covers**: General principles → Backend conventions → Pre-commit checklist

### [[frontend-visual-consistency]]
**Router for verified visual/structural conventions in the Backoffice — points to the matching sub-file in `docs/skills/references/design/`**

- **File**: `docs/skills/references/frontend-visual-consistency.md` (router) + 8 sub-files in `docs/skills/references/design/` (tokens, cards, drawers-and-modals, tables-and-lists, buttons-and-icons, forms-and-validation, services-and-error-handling, app-shell-and-auth)
- **Applies to**: Any skill that writes or generates UI code in the Backoffice
- **Tags**: `#frontend` `#backoffice` `#design` `#consistency`
- **Covers**: Real design tokens → component-area-specific conventions and documented drift to avoid repeating

### [[project-vocabulary]]
**Dicionário partilhado — o que cada termo significa exatamente neste código (Drawer vs. Modal, fatura vs. despesa, rubrica, token)**

- **File**: `docs/skills/references/project-vocabulary.md`
- **Applies to**: Any skill that describes existing code to a person, or reads a request in prose to decide what to build
- **Tags**: `#vocabulary` `#frontend` `#domain` `#communication`
- **Covers**: Drawer vs. Modal → contentores de UI → termos de domínio (fatura/despesa/rubrica) → termos de estilo → como referir um componente sem ambiguidade

---

## Backend Skills

Files live in `docs/skills/backend/`.

### [[skill-add-backend-feature]]
**Complete CRUD checklist for new REST endpoints**

- **File**: `docs/skills/backend/skill-add-backend-feature.md`
- **Time**: ~2-3 hours
- **Tags**: `#backend` `#api` `#java` `#spring` `#crud` `#checklist`
- **Covers**: ErrorCodes → DTOs → Repository → Mapper → Service → Controller → Tests
- **Use when**: Adding a new resource/feature to the backend

---

### [[skill-add-database-table]]
**Database table creation with SQL template and JPA entity**

- **File**: `docs/skills/backend/skill-add-database-table.md`
- **Time**: ~30 minutes + migrations
- **Tags**: `#database` `#postgresql` `#flyway` `#jpa` `#schema` `#migration`
- **Covers**: Planning → SQL template → Flyway migration → JPA entity → Repository
- **Use when**: Creating a new database table

---

### [[skill-add-file-upload]]
**File upload pattern with Supabase Storage and signed URLs**

- **File**: `docs/skills/backend/skill-add-file-upload.md`
- **Time**: ~1-2 hours
- **Tags**: `#files` `#storage` `#supabase` `#upload` `#validation` `#security`
- **Covers**: MIME validation → Upload → Signed URLs → Error handling
- **Use when**: Adding file/photo upload to a feature

---

### [[skill-permissions-and-auth]]
**Authorization and access control implementation**

- **File**: `docs/skills/backend/skill-permissions-and-auth.md`
- **Time**: ~30 minutes
- **Tags**: `#auth` `#permissions` `#security` `#rbac` `#ownership` `#validation`
- **Covers**: @PreAuthorize → Ownership checks → IDOR prevention → ErrorCodes
- **Use when**: Adding access control to endpoints

---

## Frontend Skills

Files live in `docs/skills/frontend/`.

### [[skill-frontend-design-system]]
**React component patterns, naming, and architecture**

- **File**: `docs/skills/frontend/skill-frontend-design-system.md`
- **Time**: Part of component creation
- **Tags**: `#frontend` `#react` `#components` `#patterns` `#typescript` `#tailwind` `#antd`
- **Covers**: Folder structure → Naming → Forms → Services → State → Styling
- **Use when**: Building any React component in the Backoffice

---

### [[skill-frontend-error-handling]]
**Centralized error handling, error codes, and messages**

- **File**: `docs/skills/frontend/skill-frontend-error-handling.md`
- **Time**: ~15 minutes per feature
- **Tags**: `#frontend` `#errors` `#validation` `#notifications` `#typescript`
- **Covers**: Error codes → Error messages → Centralized handler → Validation
- **Use when**: Handling API errors in components

---

### [[skill-frontend-integration-guide]]
**Generate frontend integration documentation from backend feature and auto-save to correct location**

- **File**: `docs/skills/frontend/skill-frontend-integration-guide.md`
- **Time**: ~15 minutes (1 routing question + 5 implementation questions + doc generation)
- **Tags**: `#frontend` `#integration` `#documentation` `#workflow` `#communication` `#backoffice`
- **Covers**: Feature detection → API contract → Component architecture → Code templates → Testing
- **Use when**: Documenting a backend feature for frontend implementation
- **Process**:
  1. You call the skill
  2. I ask: "Feature from this chat or existing?" → Determines data extraction method
  3. I ask 5 questions (location, UI, fields, workflow, integrations)
  4. I generate `.md` file and auto-save to correct folder

---

### [[skill-frontend-structure-brief]]
**Snapshot factual da estrutura atual de uma página/componente, para discutir um redesign noutra conversa**

- **File**: `docs/skills/frontend/skill-frontend-structure-brief.md`
- **Time**: ~15-20 minutos
- **Tags**: `#frontend` `#documentation` `#redesign` `#backoffice` `#communication`
- **Covers**: Identificar o subject → Recolher factos estruturais (árvore, props, estado, dados, rotas, condicionais, validação, estilo) → Escrever o brief → Gravar em `notes/design-briefs/`
- **Use when**: Antes de discutir um redesign de UI numa conversa sem acesso ao repo

---

## Process Skills

Files live in `docs/skills/process/`. Meta-workflow and commit conventions — neither strictly backend nor frontend.

### [[skill-create-new-skill]]
**Plan, write, and add a new skill to the project**

- **File**: `docs/skills/process/skill-create-new-skill.md`
- **Time**: ~30-45 minutes
- **Tags**: `#process` `#documentation` `#workflow` `#meta`
- **Covers**: Deciding if it's a skill (vs. a reference) → Metadata → Steps → SKILLS-INDEX update → `.claude/skills/` pointer → Commit
- **Use when**: You want to document a repeatable pattern as a skill

---

### [[skill-git-commits]]
**Commit message style and conventions**

- **File**: `docs/skills/process/skill-git-commits.md`
- **Time**: ~1-2 minutes per commit
- **Tags**: `#git` `#commits` `#conventions` `#style`
- **Covers**: Message format → Types → Body → Footer → Examples
- **Use when**: Before committing code

---

### [[skill-run]]
**Arranca a app localmente — backend + Backoffice — em background, com verificação por log e health check**

- **File**: `docs/skills/process/skill-run.md`
- **Time**: ~1-2 minutos
- **Tags**: `#process` `#local` `#backend` `#frontend` `#health-check`
- **Covers**: Confirmar `.env` e portas livres → arrancar backend em background → arrancar frontend em background → esperar marcador de sucesso/falha no log → confirmar com `curl` → reportar URLs
- **Use when**: Pedido para correr/arrancar/subir a app localmente, ou antes de testar/verificar uma feature na app real

---

### [[skill-stop]]
**Para a app que o /run arrancou — pelos IDs na mesma conversa, pelas portas (com o dono confirmado) noutra**

- **File**: `docs/skills/process/skill-stop.md`
- **Time**: ~30 s
- **Tags**: `#process` `#local`
- **Covers**: Ver o que escuta em 8080/5173 → parar as tarefas do /run pelo ID → confirmar as portas por fora → matar um órfão só com o caminho do projeto na linha de comando do PID ou dos pais → reportar
- **Use when**: Parar/desligar a app, libertar as portas, ou o botão Parar da Workflow App

---

### [[skill-implement-todo]]
**Orquestra o backlog: menu → âmbito → investigação → esclarecimento → prioridade → implementação sequencial**

- **File**: `docs/skills/process/skill-implement-todo.md`
- **Time**: ~1 min (ver estado) até várias horas (implementar o backlog todo)
- **Tags**: `#process` `#backlog` `#planning` `#workflow` `#orchestration`
- **Covers**: Preflight → Menu (retomar/implementar/planear/ver estado) → Investigação paralela por tema → Esclarecimento em bloco → Priorização + plano gravado → Execução com checkpoints → Bookkeeping → Fecho
- **Use when**: Avançar `notes/ToDo.md`, priorizar, planear sem implementar, retomar um plano a meio, ou ver o estado do backlog
- **Nota**: não escreve código diretamente — invoca as outras skills. Lê e mantém `notes/ToDo.md`, `notes/whatIveDone.md`, `notes/ideas.md` e `notes/roadmap/plans/`

### [[skill-refine-idea]]
**Amadurece uma ideia de funcionalidade e guarda-a no sítio certo — bullet no ToDo ou entrada com contexto em `ideas.md`**

- **File**: `docs/skills/process/skill-refine-idea.md`
- **Time**: ~5-15 min
- **Tags**: `#process` `#backlog` `#ideas` `#planning`
- **Covers**: Qual ideia (nova ou de `ideas.md`) → ler o vault (ToDo, ideas, work log, roadmap, docs) → saídas cedo (já feito, duplicado, colide) → perguntas em bloco só sobre o que falta → teste "o que / onde / como se verifica" → texto exato confirmado → edição pontual
- **Use when**: "Tenho uma ideia", "quero adicionar X", planear uma funcionalidade para mais tarde, ou passar uma ideia de `ideas.md` para o ToDo
- **Nota**: não implementa — é a entrada do ciclo; o `implement-todo` é a saída e lê o bloco `> Decidido` que esta deixa. Veio do Workflow a 2026-09-27, ainda por provar

### [[skill-plan-feature]]
**Planeia uma feature de várias sessões: entrevista → spec em `notes/roadmap/<slug>.md` → um bullet por fase no ToDo**

- **File**: `docs/skills/process/skill-plan-feature.md`
- **Time**: ~30-60 min
- **Tags**: `#process` `#planning` `#spec` `#roadmap`
- **Covers**: Dimensionar (precisa de spec?) → ler vault e código → entrevista em bloco (problema, fora de âmbito, dados, API, Backoffice, erros, permissões, paridade com o Excel) → desenho concreto → fases com ficheiro/skill/critério → spec no molde do `roadmap/assiduidade` → secção no ToDo + linha no `backlog.md`
- **Use when**: Uma funcionalidade que atravessa BD → API → Backoffice e não cabe numa sessão; o `refine-idea` diz "grande demais para uma tarefa"
- **Nota**: não implementa. O estado de execução não vive na spec — é do plano do `implement-todo` e do `backlog.md`. Veio do Workflow (origem: HomeLab) a 2026-10-30, adaptada: spec em `notes/roadmap/` em vez de `docs/features/`, sem tier de modelo, sem ADRs (decisões estruturais → `docs/architecture.md`)

### [[skill-verify-in-browser]]
**Ver uma feature do Backoffice a funcionar na app real, pela extensão do Chrome — por DOM + API, nunca por screenshot; escrita só em obra `is_test`**

- **File**: `docs/skills/process/skill-verify-in-browser.md`
- **Time**: ~10 min a preparar a sessão + ~2-5 min por verificação
- **Tags**: `#process` `#browser` `#verification` `#chrome-extension` `#frontend`
- **Covers**: Lista do que verificar → arrancar app → ligar a extensão (reiniciar Chrome, `select_browser`, `/auth/me`) → obra `is_test` por `fetch` → verificar por DOM + rede → permissões por `403` → limpar (faturas primeiro, NC antes das origens) → registar em `verificacao-browser-pendente.md`
- **Use when**: Passo 5.5 do `implement-todo` numa tarefa com UI, ou uma passagem em lote sobre `notes/verificacao-browser-pendente.md`
- **Nota**: corre **inline**, nunca num subagente — a extensão pertence à sessão principal. Nasceu do procedimento em `notes/learning.md` (2026-09-19)

### [[skill-resumir-fatura]]
**PDF de uma fatura de fornecedor → descrição por alto (artigo + soma das quantidades, sem fornecedor), confirmada pelo valor**

- **File**: `docs/skills/process/skill-resumir-fatura.md`
- **Time**: ~1-2 min por fatura
- **Tags**: `#process` `#faturas` `#betão` `#descrição`
- **Covers**: Ler todas as páginas → separar o material (betão m³, varão/arame kg) das acessórias (bombagem, deslocação) → somar por tipo, a contar as guias → confirmar qtd. × preço contra o total ilíquido → descrição sem `Fornecedor - `
- **Use when**: "Dá-me a descrição por alto / a soma do betão desta fatura"
- **Nota**: só lê, não escreve. Para lançar no Excel → `importar-faturas` do vault Vilatro. Nasceu a 2026-11-17 de três faturas (Brivel FA.20263/1871 e /1880, Fepronor FAC 26/2269)

---

## By Topic

### Code Quality (applies everywhere — reference, not a skill)
- [[code-best-practices]] — Naming, error handling conventions, pre-commit checklist

### Authentication & Security
- [[skill-permissions-and-auth]] — Authorization, access control, ownership
- [[skill-add-file-upload]] — File validation, security best practices

### Database
- [[skill-add-database-table]] — Table creation, migrations, JPA entities
- [[skill-add-backend-feature]] — Includes repository layer

### API Development
- [[skill-add-backend-feature]] — Complete REST endpoint checklist
- [[skill-add-file-upload]] — File endpoint specifics
- [[skill-permissions-and-auth]] — Securing endpoints

### Frontend Development
- [[skill-frontend-design-system]] — Components, patterns, architecture
- [[frontend-visual-consistency]] — Router to Backoffice design sub-files (tokens, drawers, tables, listings, etc.) — reference, not a skill
- [[project-vocabulary]] — Drawer vs. Modal, fatura vs. despesa, rubrica — reference, not a skill
- [[skill-frontend-error-handling]] — Error handling, validation
- [[skill-frontend-integration-guide]] — Integrating backend changes

### Communication & Process
- [[skill-git-commits]] — Clear commit messages
- [[skill-frontend-integration-guide]] — Documenting for team
- [[skill-create-new-skill]] — How to create a new skill
- [[skill-refine-idea]] — Amadurecer uma ideia e guardá-la no ToDo ou em `ideas.md`, sem implementar
- [[skill-implement-todo]] — Levar o backlog (`notes/ToDo.md`) até código, reutilizando as skills acima
- [[skill-run]] — Arrancar a app localmente (backend + Backoffice), com health check
- [[skill-stop]] — Parar a app que o /run arrancou, sem matar o que não é do projeto
- [[skill-verify-in-browser]] — Provar no browser real o que o `implement-todo` implementou
- [[skill-resumir-fatura]] — Descrição por alto de uma fatura (soma das quantidades), confirmada pelo valor

---

## Usage Flow

### Adding a New Backend Feature
```
1. skill-add-backend-feature.md     ← Main checklist (reads code-best-practices.md as it goes)
   + skill-add-database-table.md    ← If new table needed
   + skill-add-file-upload.md       ← If files involved
   + skill-permissions-and-auth.md  ← If access control needed
   + skill-git-commits.md           ← Before each commit
2. Generate frontend docs
   → skill-frontend-integration-guide.md
3. Frontend team gets docs
   + skill-frontend-design-system.md   (reads frontend-visual-consistency.md, which routes to the
   + skill-frontend-error-handling.md   right docs/skills/references/design/backoffice-<area>.md sub-file)
```

### Adding a Frontend Feature
```
1. skill-frontend-design-system.md   ← Component patterns (reads code-best-practices.md and
   + skill-frontend-error-handling.md ← Error handling      frontend-visual-consistency.md, which
                                          routes to the matching design sub-file as it writes the component)
2. Integrate with backend docs
   + skill-frontend-integration-guide.md result
3. Commit
   → skill-git-commits.md
```

---

## Folder Layout

```
docs/skills/
├── SKILLS-INDEX.md            ← This file
├── SKILLS-QUICK-REFERENCE.md  ← Fast lookup table
├── backend/                   ← 4 skills
├── frontend/                  ← 4 skills
├── process/                   ← 8 skills
└── references/                ← 3 docs + design/ (8 sub-files), not invocable
```

## Statistics

| Category | Count |
|----------|-------|
| References (not invocable) | 3 (+ 8 design sub-files) |
| Backend Skills | 4 |
| Frontend Skills | 4 |
| Process Skills | 8 |
| **Total Invocable Skills** | **16** |

---

## Last Updated

- **Date**: 2026-11-17
- **Latest**: `skill-resumir-fatura` (process) — descrição por alto de uma fatura de fornecedor (`/resumir-fatura`): soma das quantidades do material (betão em m³ sem bombagem, varão/arame em kg), confirmada pela conta qtd. × preço contra o total ilíquido; descrição sem `Fornecedor - `. Só lê.
- **Anterior (2026-10-30)**: `skill-plan-feature` (process) — planear uma feature de várias sessões (`/plan-feature`): entrevista → spec em `notes/roadmap/<slug>.md` no molde do `assiduidade.md` → um bullet por fase no ToDo + linha no `backlog.md`. Veio do Workflow, adaptada ao Worksite, ainda por provar. `refine-idea` encaminha para ela as ideias grandes demais; `implement-todo` lê a spec quando um bullet aponta para ela.
- **Anterior (2026-09-27)**: `skill-refine-idea` (process) — a entrada do ciclo: ideia em linguagem livre → lê o vault → pergunta só o que falta → bullet no ToDo (com `> Decidido`) ou entrada com contexto em `ideas.md` (`/refine-idea`). Veio do Workflow, ainda por provar. `implement-todo` passa a ler o bloco `> Decidido` e as ideias de qualquer `> Contexto (via …)`.
- **Anterior (2026-09-25)**: `skill-run` (process) — arranca backend + Backoffice localmente (`/run`), com verificação por log e health check por `curl` em vez de assumir sucesso.
- **Anterior (2026-09-19)**: `skill-verify-in-browser` (process) — o procedimento da extensão do Chrome que vivia em `notes/learning.md` passa a ser invocável (`/verify-in-browser`) e chamado pelo `implement-todo` na Fase 5.5; a secção frontend de `code-best-practices` fundida no `skill-frontend-design-system` ("Regras de base"); regra "o integration guide apaga-se ao fechar a feature".
- **Anterior (2026-09-19)**: `skill-add-file-upload` reescrita à volta de `construction_invoice_document` + `payment.proof_*` (a versão anterior ensinava o `/assets/{id}/banner` do Property-Management); `property_asset` e `ConstructionStagesPage` purgados de `skill-add-database-table` e `skill-frontend-design-system`; `implement-todo` Fase 7 passa a alimentar `backlog.md` e `learning.md`.
- **Anterior (2026-08-09)**: Added the `project-vocabulary` reference — o dicionário partilhado (Drawer vs. Modal, fatura vs. despesa, rubrica, token). Nasceu de uma confusão real: um Drawer tratado por "modal" mandava quem lê para o sub-ficheiro de design errado.
- **Anterior (2026-08-05)**: Added `skill-implement-todo` (backlog orchestration) + the three missing Backoffice design references (`forms-and-validation`, `services-and-error-handling`, `app-shell-and-auth`, all audited against this project's real code). Registered `skill-frontend-structure-brief`, which existed but was never indexed. Removed the remaining Portal/Zustand carry-overs from the skill texts — neither exists in Worksite.
- **Next to Add**: As needed (update this index when adding)

---

## Navigation Tips

- **Find by topic**: Use "By Topic" section above
- **Find by time**: Sort by "Time" estimate
- **Find by tags**: Search for `#tag` in this file
- **Cross-references**: Follow wikilinks to related skills
- **Full checklist**: Each skill file has its own detailed checklist

---

## See Also

- [[docs/skills/SKILLS-QUICK-REFERENCE.md]] — ⭐ Fast lookup (use when you type "skills")
- [[00-INDEX.md]] — Main Obsidian entry point
- [[CLAUDE.md]] — Main project documentation
- [[management/managementapi/CLAUDE.md]] — Backend-specific docs
- [[management/managementfrontend/CLAUDE.md]] — Frontend-specific docs

---

## Adding New Skills (or References)

**When creating a new skill file:**

1. First decide: is this an invocable workflow (**skill**) or a conventions doc other skills consult (**reference**)? See the callout at the top of this file.
2. Create file: `docs/skills/<category>/skill-<name>.md` (skill — `<category>` is `backend`, `frontend`, or `process`) or `docs/skills/references/<name>.md` without the `skill-` prefix (reference)
3. Follow the skill template (see any existing skill)
4. Include: Time estimate, tags, what it covers, when to use
5. Add entry to this index under the appropriate section — **References** section if it's a reference, not a numbered skill category
6. Add tags for easy filtering
7. Commit with message referencing this index
8. Update "Last Updated" date above
9. **Skills only**: create `.claude/skills/<name>/SKILL.md` at the repo root — see [[skill-create-new-skill]]. **References never get a `.claude/skills/` entry** — they're not invocable, only cited by skills.

**Template for a new skill entry:**
```markdown
### [[skill-<name>]]
**One-line description**

- **File**: `docs/skills/<category>/skill-<name>.md`
- **Time**: ~X hours/minutes
- **Tags**: `#tag1` `#tag2` `#tag3`
- **Covers**: List of topics/steps
- **Use when**: When to apply this skill
```

**Template for a new reference entry:**
```markdown
### [[<name>]]
**One-line description**

- **File**: `docs/skills/references/<name>.md`
- **Applies to**: Which skills should read this while doing their work
- **Tags**: `#tag1` `#tag2` `#tag3`
- **Covers**: List of topics/steps
```

---

**This index is the single source of truth for all skills (and references) in the project.**
Keep it updated as new ones are created.
