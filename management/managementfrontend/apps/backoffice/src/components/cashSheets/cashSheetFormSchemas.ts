import { z } from "zod";

/**
 * Formulários da folha de caixa — iguais ou mais estritos que `CashSheetLineRequestDTO` e
 * `CashSheetTopUpRequestDTO`. Texto livre por lista branca: o que uma despesa de obra escreve
 * ("Presença PSP (2h)", "Gasóleo 45,3 L", "Ref. nº 12/A"), sem `< > { } $` nem crases.
 */
const FREE_TEXT = /^[\p{L}\p{N}\s.,;:!?'"ºª%&+\-/()#€]+$/u;

/** Texto vindo de uma fatura, só com o que `FREE_TEXT` aceita — senão o formulário abria inválido. */
export const toFreeText = (value: string) =>
  value.replace(/[^\p{L}\p{N}\s.,;:!?'"ºª%&+\-/()#€]/gu, " ").replace(/\s+/g, " ").trim().slice(0, 500);

const MAX_AMOUNT = 999_999_999_999.99;

const optionalText = (max: number, tooLong: string) =>
  z
    .string()
    .trim()
    .max(max, tooLong)
    .refine((value) => value === "" || FREE_TEXT.test(value), "Tem caracteres inválidos");

const notInFuture = (value: string) => !value || value <= new Date().toISOString().slice(0, 10);

export const CashSheetLineSchema = z
  .object({
    spentOn: z.string().min(1, "A data é obrigatória"),
    description: z
      .string()
      .trim()
      .min(1, "A descrição é obrigatória")
      .max(500, "Descrição demasiado longa")
      .regex(FREE_TEXT, "A descrição tem caracteres inválidos"),
    /** "" = despesa da empresa. */
    enterpriseId: z.string(),
    /** "" = sem lote (a app escolhe-o se a obra tem um só). */
    budgetId: z.string(),
    amount: z.number().positive("O valor tem de ser positivo").max(MAX_AMOUNT, "Valor inválido"),
  })
  .refine((v) => notInFuture(v.spentOn), { message: "A data não pode ser futura", path: ["spentOn"] });

export type CashSheetLineForm = z.infer<typeof CashSheetLineSchema>;

export const CASH_TOP_UP_METHODS = ["NUMERARIO", "TRANSFERENCIA", "MULTIBANCO", "OUTRO"] as const;

export const CashSheetTopUpSchema = z
  .object({
    receivedOn: z.string().min(1, "A data é obrigatória"),
    method: z.enum(CASH_TOP_UP_METHODS),
    amount: z.number().positive("O valor tem de ser positivo").max(MAX_AMOUNT, "Valor inválido"),
    bank: optionalText(120, "Banco demasiado longo"),
    reference: optionalText(120, "Número demasiado longo"),
    notes: optionalText(1000, "Notas demasiado longas"),
  })
  .refine((v) => notInFuture(v.receivedOn), { message: "A data não pode ser futura", path: ["receivedOn"] });

export type CashSheetTopUpForm = z.infer<typeof CashSheetTopUpSchema>;
