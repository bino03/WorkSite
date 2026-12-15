import api from "@/api";
import type {
  CashSheetDetail,
  CashSheetInvoiceCandidate,
  CashSheetLinePayload,
  CashSheetRecentInvoice,
  CashSheetStatus,
  CashSheetSummary,
  CashSheetTopUpPayload,
} from "@/types/cashSheet";

/** Folhas de caixa do gestor de obra — `/cash-sheets`, só ADMIN. As escritas devolvem a folha inteira. */

export async function listCashSheets(params: {
  managerId?: string;
  status?: CashSheetStatus;
} = {}): Promise<CashSheetSummary[]> {
  return (await api.get("/cash-sheets", { params })).data;
}

export async function getCashSheet(id: string): Promise<CashSheetDetail> {
  return (await api.get(`/cash-sheets/${id}`)).data;
}

/** Abre a próxima folha do gestor (nº e transporte decide-os o backend). */
export async function openCashSheet(managerId: string): Promise<CashSheetDetail> {
  return (await api.post("/cash-sheets", { managerId })).data;
}

export async function patchCashSheet(
  id: string,
  payload: { openingBalance?: number; notes?: string },
): Promise<CashSheetDetail> {
  return (await api.patch(`/cash-sheets/${id}`, payload)).data;
}

export async function closeCashSheet(id: string): Promise<CashSheetDetail> {
  return (await api.post(`/cash-sheets/${id}/close`)).data;
}

export async function reopenCashSheet(id: string): Promise<CashSheetDetail> {
  return (await api.post(`/cash-sheets/${id}/reopen`)).data;
}

export async function addCashSheetLine(id: string, payload: CashSheetLinePayload): Promise<CashSheetDetail> {
  return (await api.post(`/cash-sheets/${id}/lines`, payload)).data;
}

export async function updateCashSheetLine(
  id: string,
  lineId: string,
  payload: CashSheetLinePayload,
): Promise<CashSheetDetail> {
  return (await api.put(`/cash-sheets/${id}/lines/${lineId}`, payload)).data;
}

export async function deleteCashSheetLine(id: string, lineId: string): Promise<CashSheetDetail> {
  return (await api.delete(`/cash-sheets/${id}/lines/${lineId}`)).data;
}

export async function addCashSheetTopUp(id: string, payload: CashSheetTopUpPayload): Promise<CashSheetDetail> {
  return (await api.post(`/cash-sheets/${id}/top-ups`, payload)).data;
}

export async function deleteCashSheetTopUp(id: string, topUpId: string): Promise<CashSheetDetail> {
  return (await api.delete(`/cash-sheets/${id}/top-ups/${topUpId}`)).data;
}

/** As últimas faturas carregadas, por pagar e sem despesa — para lançar uma despesa já com fatura. */
export async function listRecentInvoices(): Promise<CashSheetRecentInvoice[]> {
  return (await api.get("/cash-sheets/recent-invoices")).data;
}

export async function listInvoiceCandidates(id: string, lineId: string): Promise<CashSheetInvoiceCandidate[]> {
  return (await api.get(`/cash-sheets/${id}/lines/${lineId}/invoice-candidates`)).data;
}

/** Associa e paga (numerário, data da despesa). Funciona com a folha fechada. */
export async function linkInvoice(id: string, lineId: string, invoiceId: string): Promise<CashSheetDetail> {
  return (await api.put(`/cash-sheets/${id}/lines/${lineId}/invoice`, { invoiceId })).data;
}

/** Desassocia: o pagamento sai e a fatura volta a por pagar. */
export async function unlinkInvoice(id: string, lineId: string): Promise<CashSheetDetail> {
  return (await api.delete(`/cash-sheets/${id}/lines/${lineId}/invoice`)).data;
}
