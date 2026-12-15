import type { InvoiceScope, PaymentMethod } from "@/types/invoice";
import { formatDate } from "@/utils/formatters";

/** Espelho dos DTOs de `/cash-sheets` (docs/api.md → "Folhas de caixa"). */

export type CashSheetStatus = "OPEN" | "CLOSED";

export interface CashSheetSummary {
  id: string;
  /** "PG 2026/03" — iniciais do gestor, ano, nº. */
  label: string;
  managerId: string;
  managerName: string | null;
  year: number;
  number: number;
  /** Mín/máx das datas das despesas; nulos sem despesas. */
  periodFrom: string | null;
  periodTo: string | null;
  /** "Transporte". */
  openingBalance: number;
  totalTopUps: number;
  totalExpenses: number;
  balance: number;
  status: CashSheetStatus;
  closedAt: string | null;
}

export interface CashSheetLine {
  id: string;
  spentOn: string;
  description: string;
  /** Nulo = despesa da empresa. */
  enterpriseId: string | null;
  enterpriseName: string | null;
  budgetId: string | null;
  /** Só vem se a obra tem mais de um lote vivo. */
  budgetName: string | null;
  amount: number;
  invoiceId: string | null;
  invoiceNumber: string | null;
  /** Com fatura, mostra-se a obra/lote da fatura, não os escritos na linha. */
  invoiceEnterpriseName: string | null;
  invoiceBudgetName: string | null;
  paymentId: string | null;
}

export interface CashSheetTopUp {
  id: string;
  receivedOn: string;
  method: PaymentMethod;
  amount: number;
  bank: string | null;
  reference: string | null;
  notes: string | null;
}

export interface CashSheetDetail {
  summary: CashSheetSummary;
  closingBalance: number | null;
  /** "Verificou" — quem fechou. */
  closedByName: string | null;
  notes: string | null;
  /** Primeira folha do gestor — a única onde o transporte se edita. */
  first: boolean;
  /** Última folha do gestor — a única que se reabre. */
  last: boolean;
  lines: CashSheetLine[];
  topUps: CashSheetTopUp[];
}

export interface CashSheetLinePayload {
  spentOn: string;
  description: string;
  enterpriseId: string | null;
  budgetId: string | null;
  amount: number;
  /** Só ao criar: associa logo a fatura e paga-a. */
  invoiceId?: string | null;
}

export interface CashSheetTopUpPayload {
  receivedOn: string;
  method: PaymentMethod;
  amount: number;
  bank: string | null;
  reference: string | null;
  notes: string | null;
}

export interface CashSheetInvoiceCandidate {
  invoiceId: string;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  supplierName: string | null;
  enterpriseId: string | null;
  enterpriseName: string | null;
  budgetName: string | null;
  netAmount: number;
  /** Da obra da despesa — vêm primeiro. */
  sameEnterprise: boolean;
}

/** Uma das últimas faturas carregadas, para preencher uma despesa nova. */
export interface CashSheetRecentInvoice {
  invoiceId: string;
  invoiceNumber: string | null;
  invoiceDate: string | null;
  supplierName: string | null;
  description: string | null;
  scope: InvoiceScope;
  enterpriseId: string | null;
  enterpriseName: string | null;
  /** Nulo se a fatura não tem lote, ou se o lote foi apagado. */
  budgetId: string | null;
  budgetName: string | null;
  netAmount: number;
}

/** Da empresa → "Vilatro"; por identificar → "por identificar". */
export function recentInvoiceProjectLabel(invoice: CashSheetRecentInvoice): string {
  return invoice.scope === "UNIDENTIFIED"
    ? "por identificar"
    : projectLabel(invoice.enterpriseName, invoice.budgetName);
}

/** "Obra - Lote X" quando há lote; "Vilatro" para a despesa da empresa (o que o papel escreve). */
export function projectLabel(enterpriseName: string | null, budgetName: string | null): string {
  if (!enterpriseName) return "Vilatro";
  return budgetName ? `${enterpriseName} - ${budgetName}` : enterpriseName;
}

/** A obra que a linha mostra: a da fatura, se tem; senão a escrita pelo gestor. */
export function lineProjectLabel(line: CashSheetLine): string {
  return line.invoiceId
    ? projectLabel(line.invoiceEnterpriseName, line.invoiceBudgetName)
    : projectLabel(line.enterpriseName, line.budgetName);
}

/** "dd/mm/aaaa a dd/mm/aaaa" das despesas; "—" sem despesas. */
export function periodLabel(sheet: CashSheetSummary): string {
  if (!sheet.periodFrom) return "—";
  return sheet.periodFrom === sheet.periodTo
    ? formatDate(sheet.periodFrom)
    : `${formatDate(sheet.periodFrom)} a ${formatDate(sheet.periodTo)}`;
}
