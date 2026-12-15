import { z } from "zod";

/** Igual ou mais estrito que o `SiteManagerCreateRequestDTO`: nome obrigatório (≤ 120), telefone opcional. */
const PERSON_NAME = /^[\p{L}\s.'-]+$/u;
const PHONE = /^\+?[0-9\s-]{6,20}$/;

export const SiteManagerFormSchema = z.object({
  name: z
    .string()
    .trim()
    .min(1, "O nome é obrigatório")
    .max(120, "Nome demasiado longo")
    .regex(PERSON_NAME, "O nome tem caracteres inválidos"),
  phoneNumber: z
    .string()
    .trim()
    .refine((value) => value === "" || PHONE.test(value), "Nº de telefone inválido"),
});

export type SiteManagerForm = z.infer<typeof SiteManagerFormSchema>;
