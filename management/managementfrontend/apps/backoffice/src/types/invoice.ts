/**
 * Faturas de obra — espelha os DTOs de `enterprises/dto/invoice` do backend.
 *
 * A fatura é o **registo**; os ficheiros são 0..N documentos seus e a despesa é
 * a sua afetação a uma rubrica. Uma fatura sem despesa associada
 * (`allocated: false`) é o que está por classificar — é essa a caixa de entrada.
 */

import type { InvoiceReceiptSummary } from "@/types/receipt";

/** Onde a fatura vive. `PROJECT` exige obra; os outros dois proíbem-na. */
export type InvoiceScope = "PROJECT" | "COMPANY" | "UNIDENTIFIED";

/**
 * O que se passa com o papel. Segue o papel, não é escolha livre: passa a
 * `ARCHIVED` ao juntar um documento e volta a `MISSING` ao largar todos.
 */
export type InvoiceDocumentStatus = "ARCHIVED" | "MISSING" | "TO_PRINT" | "TO_REQUEST";

/** `CREDIT_NOTE` obriga a `relatedInvoiceId` e nasce sempre de uma fatura lançada. */
export type InvoiceDocumentType = "INVOICE" | "CREDIT_NOTE";

/** Só serve à UI para agrupar; nenhuma regra de negócio decide com base nisto. */
export type InvoiceDocumentKind = "ORIGINAL" | "PAGE" | "PHOTO" | "OTHER";

/**
 * Estado de pagamento de uma fatura — **derivado** de Σ(ligações) vs. líquido,
 * nunca guardado. `PARTIAL` só nasce de marcar uma fatura com um valor abaixo
 * do líquido.
 */
export type PaymentStatus = "UNPAID" | "PARTIAL" | "PAID";

/** Método do movimento. Mapa dos valores do Excel em docs/excel-parity §4. */
export type PaymentMethod = "NUMERARIO" | "MULTIBANCO" | "TRANSFERENCIA" | "OUTRO";

/**
 * Um pagamento visto do lado de uma fatura: quanto deste movimento lhe tocou
 * (`amountOnThisInvoice`), o total do movimento (`paymentAmount`) e, num
 * agregado, os números das outras faturas que ele liquidou (`alsoCovers`).
 */
export interface InvoicePaymentSummary {
  paymentId: string;
  paidOn: string;
  method: PaymentMethod;
  amountOnThisInvoice: number;
  paymentAmount: number;
  reference: string | null;
  notes: string | null;
  /** Signed URL — só vem no detalhe. */
  proofUrl: string | null;
  proofFilename: string | null;
  registeredBy: string | null;
  registeredByName: string | null;
  registeredAt: string;
  alsoCovers: string[];
  /** Criado por uma folha de caixa: não se anula aqui (CASH_011), desassocia-se na folha. */
  fromCashSheet: boolean;
}

/**
 * Quanto da fatura já está posto em rubricas.
 *
 * `PROVISIONAL` não é "incompleta": é a fatura que foi pedida ao fornecedor e
 * ainda não chegou, classificada na mesma com as despesas a zero, para a
 * rubrica já saber que ela vem aí. Distingue-se de `PARTIAL` (tem total, falta
 * repartir) porque só assim se conseguem contar.
 */
export type AllocationStatus = "NONE" | "PROVISIONAL" | "PARTIAL" | "COMPLETE";

/**
 * Uma rubrica por onde a fatura está repartida, e quanto lhe toca.
 *
 * Desde a `V32` podem ser várias: a folha do armazém que traz cimento e
 * ferragens deixa de ter de ir toda para o mesmo sítio. `amount` é zero numa
 * fatura ainda sem total, e negativo numa nota de crédito.
 */
export interface InvoiceAllocation {
  expenseId: string;
  budgetItemId: string | null;
  budgetItemCode: string | null;
  budgetItemName: string | null;
  amount: number | null;
  /** A rubrica ainda tem filhas que aceitam despesas — mesma regra do ecrã "Classificar". */
  chapter: boolean;
}

/** Uma linha da repartição, do lado de quem a envia. */
export interface InvoiceSplitLine {
  budgetItemId: string;
  amount: number | null;
}

/**
 * De onde veio a sugestão de rubrica. Não há níveis de regras declaradas: as
 * `supplier_rubric_rule` ficaram de fora da fase 4 (o histórico chega, e
 * corrige-se sozinho).
 */
export type RubricSuggestionSource = "HISTORY_PROJECT" | "HISTORY_GLOBAL";

/**
 * A rubrica que esta fatura provavelmente merece, e **porquê**.
 *
 * O porquê não é decoração: uma sugestão sem origem aceita-se sem pensar, e
 * classificar mal vai direto ao gasto por rubrica. A frase vem pronta do
 * backend.
 */
export interface RubricSuggestion {
  budgetItemId: string;
  code: string | null;
  name: string;
  source: RubricSuggestionSource;
  explanation: string;
  /** A obra de onde veio o palpite — só em `HISTORY_GLOBAL`. */
  referenceEnterprise: string | null;
}

/** O que aconteceu a cada fatura de um lote — melhor esforço, não tudo-ou-nada. */
export interface BatchAllocateResult {
  succeeded: number;
  failures: {
    invoiceId: string;
    invoiceNumber: string | null;
    errorCode: string;
    message: string;
  }[];
}

/**
 * Uma nota de crédito vista do lado da fatura que ela credita. `totalAmount` é
 * o valor da NC (**positivo**); o líquido da fatura é `total − Σ desses valores`.
 */
export interface CreditNoteRef {
  id: string;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  totalAmount: number | null;
  documentStatus: InvoiceDocumentStatus;
}

/**
 * Uma linha do histórico de transferências de uma fatura (fase 5). Só vem no
 * detalhe (`getInvoice`); nas listas é sempre `[]`. É uma projeção das entradas
 * `transfer` do `activity_log`.
 */
export interface InvoiceTransferSummary {
  transferredAt: string;
  fromScope: InvoiceScope;
  fromEnterpriseId: string | null;
  fromEnterpriseName: string | null;
  toScope: InvoiceScope;
  toEnterpriseId: string | null;
  toEnterpriseName: string | null;
  /** Nulos nas transferências antigas e quando a obra não tinha lote. */
  fromLotName: string | null;
  toLotName: string | null;
  reason: string;
  byName: string;
}

/**
 * Um ficheiro da fatura. Desde a V24 são 0..N por fatura: a foto tirada na obra
 * e o PDF que o fornecedor mandou depois são o mesmo documento fiscal.
 */
export interface InvoiceDocument {
  id: string;
  /** Signed URL — só vem no detalhe (`getInvoice`). */
  fileUrl: string | null;
  thumbnailUrl: string | null;
  originalFilename: string | null;
  mimeType: string | null;
  sizeBytes: number | null;
  originalSizeBytes: number | null;
  kind: InvoiceDocumentKind;
  /** Só para PDFs partidos página a página. */
  pageNumber: number | null;
  uploadedBy: string | null;
  uploadedByName: string | null;
  uploadedAt: string;
}

/** Espelha `InvoiceDueDate.Basis` do backend. */
export type InvoiceDueDateBasis =
  | "MANUAL"
  | "SUPPLIER_TERM"
  | "NOT_APPLICABLE"
  | "NO_SUPPLIER_NIF"
  | "SUPPLIER_NOT_IN_CATALOG"
  | "NO_PAYMENT_TERM"
  | "NO_INVOICE_DATE";

export interface ConstructionInvoice {
  id: string;
  /** Nulo quando `scope` não é `PROJECT` — despesa da empresa ou quarentena. */
  enterpriseId: string | null;
  /** Nulo enquanto a fatura não tem lote — numa obra de vários lotes é preciso antes de classificar. */
  budgetId: string | null;
  scope: InvoiceScope;
  documentType: InvoiceDocumentType;
  /** A fatura que esta nota de crédito corrige. */
  relatedInvoiceId: string | null;
  documentStatus: InvoiceDocumentStatus;
  /** Descrição da despesa, guardada na própria fatura (folha `Despesas`). */
  description: string | null;
  /** Notas livres da quarentena: de quem se suspeita, e a quem perguntar. */
  possibleEnterprises: string | null;
  askWhom: string | null;

  supplierName: string | null;
  supplierNif: string | null;
  /** IBAN da ficha do fornecedor com este NIF (um por banco, sem espaços); vazio sem ficha ou sem IBAN. */
  supplierIbans: string[];
  invoiceNumber: string | null;
  invoiceAtcud: string | null;
  /** Null quando o QR não foi lido — ver `needsReview`. */
  invoiceDate: string | null;
  totalAmount: number | null;
  taxableAmount: number | null;
  taxAmount: number | null;
  notes: string | null;

  // ── vencimento — derivado, nunca coluna ──
  /** O vencimento manual se houver, senão data da fatura + prazo do fornecedor. Null = sem prazo. */
  dueDate: string | null;
  /** O vencimento escrito à mão nesta fatura; prevalece sobre o calculado. */
  dueDateOverride: string | null;
  /** De onde vem o `dueDate`, ou porque falta. */
  dueDateBasis: InvoiceDueDateBasis;

  /** Falta a data ou o total; não dá para associar enquanto assim estiver. */
  needsReview: boolean;

  /** Tem pelo menos uma despesa. Não diz se está repartida a 100% — isso é o `allocationStatus`. */
  allocated: boolean;
  /**
   * Os quatro campos seguintes descrevem a afetação **quando há exatamente
   * uma** — o caso normal, e o que quase toda a UI lê. Numa fatura repartida
   * vêm a `null` de propósito: apontar para a primeira mentiria sobre as
   * outras. A verdade completa é `allocations`.
   */
  expenseId: string | null;
  budgetItemId: string | null;
  budgetItemCode: string | null;
  budgetItemName: string | null;
  /** Todas as rubricas por onde a fatura está repartida (fase 4). */
  allocations: InvoiceAllocation[];
  allocationStatus: AllocationStatus;
  /** `total − Σ despesas`. Null quando a fatura ainda não tem total. */
  unallocatedAmount: number | null;

  /**
   * Os documentos da fatura, do mais antigo para o mais recente. Os campos
   * soltos abaixo descrevem o **primeiro** deles e continuam a existir de
   * propósito — é o que evita reescrever tudo o que já os lê.
   */
  documents: InvoiceDocument[];

  // ── pagamento (fase 2) — estado derivado, nunca coluna ──
  paymentStatus: PaymentStatus;
  paidAmount: number;
  /** O que há a pagar: `totalAmount − creditNoteTotal`. */
  netAmount: number | null;
  /** Os movimentos que tocaram esta fatura, do mais antigo ao mais recente. */
  payments: InvoicePaymentSummary[];

  // ── notas de crédito (fase 3) ──
  /** Σ do valor das NC ligadas a esta fatura. Zero quando não tem nenhuma. */
  creditNoteTotal: number;
  /** As NC ligadas a esta fatura, da mais recente para a mais antiga. */
  creditNotes: CreditNoteRef[];

  // ── transferências (fase 5) — só no detalhe, nas listas é `[]` ──
  transfers: InvoiceTransferSummary[];

  // ── recibos de fornecedor — só no detalhe, nas listas é `[]` ──
  receipts: InvoiceReceiptSummary[];

  /** Só vem no detalhe (`getInvoice`) — nas listas é sempre null. */
  fileUrl: string | null;
  thumbnailUrl: string | null;
  originalFilename: string | null;
  mimeType: string | null;
  sizeBytes: number | null;
  /** Tamanho do ficheiro que foi carregado, antes de qualquer compressão no servidor. */
  originalSizeBytes: number | null;
  uploadedBy: string | null;
  uploadedByName: string | null;
  uploadedAt: string;

  sentToAccountant: boolean;
  sentToAccountantBy: string | null;
  sentToAccountantByName: string | null;
  sentToAccountantByRole: "ADMIN" | "EMPLOYEE" | "ACCOUNTANT" | null;
  sentToAccountantAt: string | null;

  // ── aprovação para pagamento — pagar sem ela avisa, não bloqueia ──
  approvedForPayment: boolean;
  approvedForPaymentBy: string | null;
  approvedForPaymentByName: string | null;
  approvedForPaymentAt: string | null;

  createdBy: string | null;
  createdByName: string | null;
  createdAt: string;
  updatedAt: string;
}

/**
 * Correção manual. `taxableAmount`/`taxAmount` não entram aqui: são o que o QR
 * da AT declarou e não se editam — o backend deixa-os intactos.
 */
export interface ConstructionInvoiceUpsert {
  supplierName?: string | null;
  supplierNif?: string | null;
  invoiceNumber?: string | null;
  invoiceAtcud?: string | null;
  invoiceDate?: string | null;
  totalAmount?: number | null;
  notes?: string | null;
  description?: string | null;
  /**
   * `ARCHIVED` e `MISSING` não se escolhem à mão — quem os põe é o backend, ao
   * juntar ou largar documentos. Editável só entre os outros dois.
   */
  documentStatus?: Exclude<InvoiceDocumentStatus, "ARCHIVED" | "MISSING"> | null;
  possibleEnterprises?: string | null;
  askWhom?: string | null;
}

/**
 * Registar uma fatura **sem ficheiro** — a que está por pedir ou por imprimir,
 * e a via de entrada das despesas da empresa e das faturas por identificar.
 *
 * `enterpriseId` é obrigatório sse `scope === "PROJECT"`, e proibido nos outros
 * dois casos: é o mesmo check que a base de dados impõe
 * (`ck_invoice_scope_enterprise`), validado no serviço para o erro sair legível.
 */
export interface InvoiceRegisterPayload {
  scope: InvoiceScope;
  enterpriseId?: string | null;
  supplierName?: string | null;
  supplierNif?: string | null;
  invoiceNumber?: string | null;
  invoiceAtcud?: string | null;
  invoiceDate?: string | null;
  totalAmount?: number | null;
  description?: string | null;
  /** `ARCHIVED` é recusado pelo backend: sem ficheiro não há nada arquivado. */
  documentStatus?: Exclude<InvoiceDocumentStatus, "ARCHIVED"> | null;
  possibleEnterprises?: string | null;
  askWhom?: string | null;
  notes?: string | null;
}

// ── transferências (fase 5) ──

/**
 * Corpo de `POST /construction-invoices/{id}/transfer`. `targetEnterpriseId` é
 * obrigatório sse `targetScope === "PROJECT"` e proibido nos outros dois
 * (`ck_invoice_scope_enterprise`). `reason` nunca vazia.
 */
export interface InvoiceTransferPayload {
  targetScope: InvoiceScope;
  targetEnterpriseId?: string | null;
  reason: string;
  /** Lote de destino (só `PROJECT`). Na mesma obra é o que torna isto uma mudança de lote. */
  targetBudgetId?: string | null;
  /** Mudança de lote: passar as despesas para as rubricas com o mesmo código no destino. */
  keepRubrics?: boolean;
}

/**
 * `GET /construction-invoices/{id}/lot-move-preview` — que rubrica do lote de
 * destino corresponde (mesmo código) a cada despesa da fatura e das NC ligadas.
 * `canKeep` só quando todas têm par: tudo ou nada.
 */
export interface InvoiceLotMovePreview {
  canKeep: boolean;
  lines: {
    creditNote: boolean;
    fromCode: string | null;
    fromName: string | null;
    amount: number | null;
    toBudgetItemId: string | null;
    toCode: string | null;
    toName: string | null;
  }[];
}

/**
 * Resposta da transferência: a fatura já no novo âmbito e se vale a pena propor
 * registar uma inconsistência (tinha repartição, pagamentos ou NC).
 */
export interface InvoiceTransferResult {
  invoice: ConstructionInvoice;
  suggestIncident: boolean;
}

// ── pagamentos (fase 2) ──

/** Corpo (parte `payment`) de `POST /construction-invoices/{id}/payments`. */
export interface MarkPaidPayload {
  paidOn: string;
  method: PaymentMethod;
  /** Por omissão paga o que falta liquidar. Abaixo disso → `PARTIAL`. */
  amount?: number | null;
  reference?: string | null;
  notes?: string | null;
}

/** Corpo (parte `payment`) de `POST /construction-invoices/payments` (agregado). */
export interface AggregatePaymentPayload extends MarkPaidPayload {
  invoiceIds: string[];
  /** Obrigatório no agregado: o valor do movimento. */
  amount: number;
}

export interface PaymentAllocation {
  invoiceId: string;
  invoiceNumber: string | null;
  supplierName: string | null;
  amount: number;
}

export interface PaymentResponse {
  id: string;
  paidOn: string;
  method: PaymentMethod;
  amount: number;
  reference: string | null;
  notes: string | null;
  proofUrl: string | null;
  proofFilename: string | null;
  registeredBy: string | null;
  registeredByName: string | null;
  registeredAt: string;
  allocations: PaymentAllocation[];
}

/** Uma fatura que não coube num agregado porque o movimento não chegou. */
export interface LeftOutInvoice {
  invoiceId: string;
  invoiceNumber: string | null;
  supplierName: string | null;
  remaining: number;
}

/**
 * `created: false` → nada foi gravado. Se o movimento foi **menor** que a soma,
 * `leftOut` diz que faturas tirar da seleção.
 */
export interface AggregatePaymentResult {
  created: boolean;
  payment: PaymentResponse | null;
  leftOut: LeftOutInvoice[];
  selectedTotal: number;
  movementAmount: number;
}

// ── notas de crédito (fase 3) ──

/**
 * Uma linha da repartição negativa proposta pelo backend, na proporção das
 * despesas da fatura de origem. `amount` já vem negativo.
 */
export interface ProposedExpense {
  budgetItemId: string;
  budgetItemCode: string | null;
  budgetItemName: string | null;
  amount: number;
}

/**
 * A proposta de repartição de uma NC. `originAllocated: false` = a fatura de
 * origem não tem despesa nenhuma, logo a NC também não gera nenhuma.
 */
export interface CreditNoteSplitPreview {
  originAllocated: boolean;
  /** Soma das linhas propostas — deve ser `-totalAmount` da NC. */
  total: number;
  lines: ProposedExpense[];
}

/** Uma linha confirmada da repartição. O sinal é indiferente: o backend grava negativo. */
export interface CreditNoteExpenseLine {
  budgetItemId: string;
  amount: number;
}

/**
 * Corpo de `POST /construction-invoices/{originId}/credit-notes`.
 *
 * `totalAmount` é **positivo** — o valor da NC; o sinal negativo só aparece nas
 * despesas que ela gera. O âmbito e a obra herdam-se da origem e não se enviam.
 * Na fase 3, `expenses` tem 0 ou 1 linha (a origem só tem uma rubrica).
 */
export interface CreditNoteCreatePayload {
  totalAmount: number;
  invoiceNumber?: string | null;
  invoiceAtcud?: string | null;
  invoiceDate?: string | null;
  /** Por omissão herda o da origem. Diferente → grava com aviso, não bloqueia. */
  supplierNif?: string | null;
  description?: string | null;
  notes?: string | null;
  /** `ARCHIVED` é recusado: uma NC registada à mão não tem ficheiro. */
  documentStatus?: Exclude<InvoiceDocumentStatus, "ARCHIVED"> | null;
  expenses?: CreditNoteExpenseLine[];
}

/** Fatura já registada com o mesmo ATCUD. Aviso, não bloqueio. */
export interface DuplicateInvoiceRef {
  invoiceId: string;
  supplierName: string | null;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  totalAmount: number | null;
  budgetItemCode: string | null;
  budgetItemName: string | null;
}

export interface InvoiceUploadResult {
  invoice: ConstructionInvoice;
  /** `false` não é erro — é fornecedor estrangeiro, documento antigo ou digitalização má. */
  qrRead: boolean;
  duplicates: DuplicateInvoiceRef[];
  /** Frases já em português, prontas a mostrar. */
  warnings: string[];
}

/**
 * Resultado de ler uma fatura sem a gravar — o "Enviar" do carregamento em
 * duas fases. Nada foi tocado no Storage nem na base de dados.
 */
export interface InvoicePreviewResult {
  qrRead: boolean;
  /**
   * Colide com uma fatura já registada neste projeto. `false` não garante que
   * não haja uma cópia idêntica no mesmo lote ainda por guardar — só compara
   * com o que já está persistido.
   */
  duplicate: boolean;
  /** Frase pronta a mostrar, identificando a fatura com que colide. */
  duplicateMessage: string | null;
  supplierName: string | null;
  supplierNif: string | null;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  totalAmount: number | null;
  needsReview: boolean;
  /**
   * O campo `D` do QR da AT, em bruto: `"FT"`, `"FS"`, …, ou `"NC"`. Null quando
   * não houve QR. Uma `"NC"` não se regista por aqui — é o fluxo de nota de
   * crédito, a partir da fatura de origem.
   */
  documentType: string | null;
  warnings: string[];
}

export interface BudgetItemSuggestion {
  budgetItemId: string;
  code: string | null;
  name: string;
}

export interface InvoiceFilters {
  /** `false` = a caixa de entrada (o que está por classificar). */
  allocated: boolean | null;
  needsReview: boolean | null;
  /** `true` = só as por liquidar (pago < líquido, ou ainda sem total). */
  outstanding: boolean | null;
  /** `true` = pelo menos uma linha de repartição ainda está ao capítulo (só faz sentido numa obra). */
  atChapter: boolean | null;
  sentToAccountant: boolean | null;
  from: string | null;
  to: string | null;
  q: string;
  page: number;
  size: number;

  // ── pesquisa avançada (2026-09-21) — todos opcionais, cumuláveis com os de cima ──
  /** NIF exato; `supplierName` é só para mostrar o que ficou escolhido. */
  supplierNif: string | null;
  supplierName: string | null;
  documentType: InvoiceDocumentType | null;
  documentStatus: InvoiceDocumentStatus | null;
  /** Mais fino do que `outstanding` (que junta `UNPAID` e `PARTIAL`). */
  paymentStatus: PaymentStatus | null;
  allocationStatus: AllocationStatus | null;
  minAmount: number | null;
  maxAmount: number | null;
  /** Rubrica; o backend apanha também tudo o que está por baixo dela. `budgetItemLabel` é só para mostrar. */
  budgetItemId: string | null;
  budgetItemLabel: string | null;
  /** Só em "A pagar" (2026-11-13): o modal mostra-os só lá, e a lista da obra ignora-os. */
  dueBucket: DueBucket | null;
  approvedForPayment: boolean | null;
  /** Lotes da fatura (um ou vários — 2026-11-17); vazio = todos. Só faz sentido numa obra com vários. Apanha também as que ainda não têm rubrica. */
  budgetIds: string[];
}

/**
 * As chaves da pesquisa avançada — o que o modal edita e o "Limpar filtros" apaga.
 *
 * `budgetId` NÃO está aqui de propósito (2026-10-06): o lote saiu do modal para o
 * dropdown da barra, e é navegação, não pesquisa avançada. Fora desta lista, não
 * conta para o badge do botão "Filtros", o `apply()` do modal não lhe mexe, e o
 * "Limpar filtros" não o apaga — limpa-se no próprio dropdown, em "Todos os lotes".
 */
export const ADVANCED_INVOICE_FILTER_KEYS = [
  "outstanding",
  "sentToAccountant",
  "from",
  "to",
  "supplierNif",
  "documentType",
  "documentStatus",
  "paymentStatus",
  "allocationStatus",
  "minAmount",
  "maxAmount",
  "budgetItemId",
  "dueBucket",
  "approvedForPayment",
] as const satisfies readonly (keyof InvoiceFilters)[];

/** Nada ligado, primeira página — o ponto de partida de qualquer lista. `size` é a do chamador. */
export const EMPTY_INVOICE_FILTERS: InvoiceFilters = {
  allocated: null,
  needsReview: null,
  outstanding: null,
  atChapter: null,
  sentToAccountant: null,
  from: null,
  to: null,
  q: "",
  page: 0,
  size: 20,
  supplierNif: null,
  supplierName: null,
  documentType: null,
  documentStatus: null,
  paymentStatus: null,
  allocationStatus: null,
  minAmount: null,
  maxAmount: null,
  budgetItemId: null,
  dueBucket: null,
  approvedForPayment: null,
  budgetIds: [],
  budgetItemLabel: null,
};

/* ========= Importação da folha "Despesas" do Excel (fase 6) ========= */

/** Um erro que impede a importação, preso à linha do Excel (1-based; 0 = a folha toda). */
export interface ExpensesImportIssue {
  excelRow: number;
  message: string;
}

export type ExpensesImportQuestionKind = "CREDIT_NOTE_ORIGIN" | "AGGREGATE_PAYMENT";

export interface ExpensesImportQuestion {
  /** Estável entre o dryRun e a gravação — deriva da linha do Excel. */
  id: string;
  kind: ExpensesImportQuestionKind;
  text: string;
  excelRows: number[];
  options: { value: string; label: string }[];
}

export interface ExpensesImportLine {
  excelRow: number;
  rubricCode: string | null;
  rubricLabel: string | null;
  amount: number | null;
}

/** Uma fatura tal como foi lida, já com as linhas do mesmo nº juntas. */
export interface ExpensesImportInvoice {
  key: string;
  excelRows: number[];
  invoiceNumber: string | null;
  documentStatus: InvoiceDocumentStatus | null;
  invoiceDate: string | null;
  description: string | null;
  totalAmount: number | null;
  creditNote: boolean;
  creditNoteOrigin: string | null;
  manualExpense: boolean;
  paymentStatus: PaymentStatus;
  paymentMethod: PaymentMethod | null;
  paidOn: string | null;
  paidAmount: number | null;
  paymentReference: string | null;
  sentToAccountant: boolean;
  notes: string | null;
  supplierName: string | null;
  supplierNif: string | null;
  duplicate: boolean;
  /** Só na quarentena: as colunas "Obras possíveis" e "Perguntar a" da folha "Por identificar". */
  possibleEnterprises: string | null;
  askWhom: string | null;
  /** Só na quarentena: para onde segue depois de entrar (nome da obra ou "Despesas da empresa"), quando "Empreendimento" está preenchido. */
  transferTo: string | null;
  lines: ExpensesImportLine[];
}

export interface ExpensesImportResult {
  dryRun: boolean;
  scope: InvoiceScope;
  sheetName: string;
  rowCount: number;
  invoiceCount: number;
  creditNoteCount: number;
  manualExpenseCount: number;
  /** Quantas faturas da quarentena são transferidas logo para a obra/empresa da coluna "Empreendimento". */
  transferredCount: number;
  paidCount: number;
  partiallyPaidCount: number;
  unpaidCount: number;
  parsedTotal: number;
  sheetTotal: number | null;
  totalDifference: number | null;
  errors: ExpensesImportIssue[];
  /** Frases já em português, prontas a mostrar — não são códigos. */
  warnings: string[];
  questions: ExpensesImportQuestion[];
  invoices: ExpensesImportInvoice[];
}

export interface ExpensesImportAnswer {
  questionId: string;
  value: string;
}

/** O que está por classificar numa obra: quantas faturas e quanto valem (NC não entram). */
export interface PendingInvoicesSummary {
  count: number;
  total: number;
}

/**
 * O que ainda falta pagar nas faturas por liquidar de uma lista — calculado
 * sobre todas as faturas do filtro, não só as da página. As sem total contam
 * em `count` e em `withoutTotalCount`, mas valem 0 em `total`.
 */
/**
 * `GET /construction-invoices/outstanding` — as faturas por liquidar de todas as
 * obras e da empresa, já pela ordem de urgência. Os números são da lista
 * filtrada inteira, não da página.
 */
export interface OutstandingByUrgency {
  invoices: ConstructionInvoice[];
  /** Nome de cada obra da página, por id. As despesas da empresa não têm obra. */
  enterpriseNames: Record<string, string>;
  page: number;
  size: number;
  totalElements: number;
  total: number;
  overdueCount: number;
  overdueTotal: number;
  withoutDueDateCount: number;
  /**
   * Os fornecedores com faturas por liquidar dentro dos outros filtros (todos
   * menos o de fornecedor), por nome — as opções desse filtro. `name` é nulo
   * quando nem o catálogo nem a fatura o têm.
   */
  suppliers: { nif: string; name: string | null }[];
}

/**
 * As faixas de vencimento de "A pagar", cumulativas: `MONTH` (hoje a hoje+30)
 * inclui `WEEK` (hoje a hoje+7); nenhuma inclui as vencidas.
 */
export type DueBucket = "OVERDUE" | "WEEK" | "MONTH" | "NONE";

/** `enterpriseId` e `company` excluem-se — o backend devolve 400 aos dois juntos. */
export interface OutstandingByUrgencyParams {
  enterpriseId?: string;
  company?: boolean;
  supplierNif?: string;
  dueBucket?: DueBucket;
  approvedForPayment?: boolean;
  sentToAccountant?: boolean;
  // A pesquisa avançada (2026-11-13), o mesmo que a lista da obra aceita.
  q?: string;
  documentStatus?: InvoiceDocumentStatus;
  paymentStatus?: PaymentStatus;
  allocationStatus?: AllocationStatus;
  from?: string;
  to?: string;
  minAmount?: number;
  maxAmount?: number;
  /** Só com `enterpriseId` — o backend devolve 400 sem a obra. */
  budgetItemId?: string;
  page: number;
  size: number;
}

export interface OutstandingInvoicesSummary {
  count: number;
  total: number;
  withoutTotalCount: number;
}

/** `GET …/enterprise/{id}/totals-summary` — total, pago e a pagar do filtro (sem NC). */
export interface InvoiceTotalsSummary {
  count: number;
  total: number;
  paidCount: number;
  /** Inclui o pago das parciais: `total = paid + outstanding`. */
  paid: number;
  outstandingCount: number;
  outstanding: number;
  withoutTotalCount: number;
  /** Das por liquidar com total, as que já passaram o vencimento (mesma regra da página "A pagar"). */
  overdueCount: number;
  /** O que falta pagar dessas — parte do `outstanding`. */
  overdue: number;
}

/**
 * Uma linha de `GET /construction-invoices/search` — a pesquisa global do
 * header (Ctrl+K). Leve: o detalhe vem do `getInvoice` quando se clica.
 * `enterpriseName` é null na empresa e na quarentena.
 */
export interface InvoiceSearchResult {
  id: string;
  documentType: InvoiceDocumentType;
  scope: InvoiceScope;
  enterpriseId: string | null;
  enterpriseName: string | null;
  /** O lote, só quando a obra tem mais de um. */
  budgetName?: string | null;
  invoiceNumber: string | null;
  supplierName: string | null;
  supplierNif: string | null;
  invoiceDate: string | null;
  totalAmount: number | null;
  paymentStatus: PaymentStatus;
}

/**
 * Os filtros da pesquisa global (2026-11-10). Com qualquer um, `q` deixa de ser
 * obrigatório. `OUTSTANDING` = por pagar + parcial; com o filtro de pagamento
 * ativo, as notas de crédito saem.
 */
export interface GlobalInvoiceSearchParams {
  q?: string;
  enterpriseId?: string;
  scope?: InvoiceScope;
  supplierNif?: string;
  paymentStatus?: PaymentStatus | "OUTSTANDING";
  size?: number;
}
