import { useEffect, useMemo, useState } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Alert, Button, DatePicker, Drawer, Input, InputNumber, Select, Space, Typography } from "antd";
import dayjs from "dayjs";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { addCashSheetLine, updateCashSheetLine } from "@/services/cashSheetService";
import type { BackupEnterpriseOption } from "@/services/enterpriseService";
import type { CashSheetDetail, CashSheetLine, CashSheetRecentInvoice } from "@/types/cashSheet";
import Label from "@/components/common/Label";
import { CashSheetLineSchema, toFreeText, type CashSheetLineForm } from "./cashSheetFormSchemas";
import { RecentInvoicePicker } from "./RecentInvoicePicker";

const { Text } = Typography;

interface Props {
  open: boolean;
  sheetId: string;
  /** Nulo = nova despesa. */
  line: CashSheetLine | null;
  enterprises: BackupEnterpriseOption[];
  onClose: () => void;
  onSaved: (sheet: CashSheetDetail) => void;
}

const COMPANY = "";

/** O que a fatura escreve na descrição: a dela, ou o fornecedor se não tem. */
const descriptionOf = (invoice: CashSheetRecentInvoice | null) =>
  toFreeText(invoice?.description || invoice?.supplierName || "");

function initialValues(line: CashSheetLine | null): CashSheetLineForm {
  return line
    ? {
        spentOn: line.spentOn,
        description: line.description,
        enterpriseId: line.enterpriseId ?? COMPANY,
        budgetId: line.budgetId ?? "",
        amount: line.amount,
      }
    : { spentOn: dayjs().format("YYYY-MM-DD"), description: "", enterpriseId: COMPANY, budgetId: "", amount: 0 };
}

/**
 * Uma despesa da folha. Sem obra = despesa da empresa. O lote só se pede quando a obra tem mais
 * de um (com um só, o backend escolhe-o — `CASH_013` se faltar).
 *
 * Uma despesa nova pode nascer de uma das últimas faturas: preenche o formulário e, ao lançar, fica
 * associada e paga. O valor (tem de ser o líquido) e a obra/lote que a fatura já tem ficam bloqueados.
 */
export function CashSheetLineDrawer({ open, sheetId, line, enterprises, onClose, onSaved }: Props) {
  const {
    control,
    handleSubmit,
    reset,
    setValue,
    getValues,
    formState: { errors, isValid, isSubmitting },
  } = useForm<CashSheetLineForm>({
    resolver: zodResolver(CashSheetLineSchema),
    mode: "onChange",
    defaultValues: initialValues(line),
  });

  const [invoice, setInvoice] = useState<CashSheetRecentInvoice | null>(null);

  useEffect(() => {
    if (!open) return;
    reset(initialValues(line));
    setInvoice(null);
  }, [open, line, reset]);

  const selectInvoice = (next: CashSheetRecentInvoice | null) => {
    if (next?.invoiceId === invoice?.invoiceId) return;
    const current = getValues();
    const blank = initialValues(null);
    const today = blank.spentOn;
    // O que o utilizador escreveu à mão na descrição não se perde; o que veio da fatura anterior, sim.
    const untouched = current.description === "" || current.description === descriptionOf(invoice);
    // Retirar a fatura limpa o que ela tinha preenchido; uma por identificar não mexe na obra escolhida.
    const keepsProject = next?.scope === "UNIDENTIFIED" && (!invoice || invoice.scope === "UNIDENTIFIED");
    reset(
      {
        spentOn: next?.invoiceDate && next.invoiceDate <= today ? next.invoiceDate : next ? today : current.spentOn,
        description: untouched ? descriptionOf(next) : current.description,
        enterpriseId: keepsProject ? current.enterpriseId : next?.enterpriseId ?? COMPANY,
        budgetId: keepsProject ? current.budgetId : next?.budgetId ?? "",
        amount: next?.netAmount ?? blank.amount,
      },
      { keepDefaultValues: true },
    );
    setInvoice(next);
  };

  const enterpriseId = useWatch({ control, name: "enterpriseId" });
  const budgetId = useWatch({ control, name: "budgetId" });
  const lots = useMemo(
    () => enterprises.find((e) => e.id === enterpriseId)?.lots ?? [],
    [enterprises, enterpriseId],
  );
  const needsLot = lots.length > 1;
  const hasInvoice = line?.invoiceId != null;
  const projectLocked = invoice !== null && invoice.scope !== "UNIDENTIFIED";
  const lotLocked = projectLocked && invoice.budgetId !== null;

  const enterpriseOptions = useMemo(() => {
    const options = enterprises.map((e) => ({ value: e.id, label: e.isTest ? `${e.name} (teste)` : e.name }));
    if (invoice?.enterpriseId && !enterprises.some((e) => e.id === invoice.enterpriseId)) {
      options.push({ value: invoice.enterpriseId, label: invoice.enterpriseName ?? "—" });
    }
    return [{ value: COMPANY, label: "Vilatro (despesa da empresa)" }, ...options];
  }, [enterprises, invoice]);

  const onSubmit = handleSubmit(async (values) => {
    const payload = {
      spentOn: values.spentOn,
      description: values.description,
      enterpriseId: values.enterpriseId || null,
      budgetId: (needsLot || lotLocked) && values.budgetId ? values.budgetId : null,
      amount: values.amount,
    };
    try {
      const saved = line
        ? await updateCashSheetLine(sheetId, line.id, payload)
        : await addCashSheetLine(sheetId, { ...payload, invoiceId: invoice?.invoiceId ?? null });
      notificationService.success(
        line ? "Despesa atualizada." : invoice ? "Despesa lançada e fatura paga." : "Despesa lançada.",
      );
      onSaved(saved);
      onClose();
    } catch (error) {
      ErrorHandler.handle(error);
    }
  });

  const fieldError = (message?: string) =>
    message ? (
      <Text type="danger" style={{ fontSize: 12 }}>
        {message}
      </Text>
    ) : null;

  return (
    <Drawer
      title={line ? "Editar despesa" : "Nova despesa"}
      open={open}
      onClose={onClose}
      width={line ? 600 : 720}
      destroyOnClose
      footer={
        <Space style={{ display: "flex", justifyContent: "flex-end" }}>
          <Button onClick={onClose} disabled={isSubmitting}>
            Cancelar
          </Button>
          <Button
            type="primary"
            onClick={onSubmit}
            loading={isSubmitting}
            disabled={!isValid || (needsLot && !budgetId)}
          >
            {line ? "Guardar" : invoice ? "Lançar e pagar fatura" : "Lançar"}
          </Button>
        </Space>
      }
    >
      <div style={{ display: "flex", flexDirection: "column", gap: "13.6px" }}>
        {!line && <RecentInvoicePicker selected={invoice} onSelect={selectInvoice} disabled={isSubmitting} />}
        {invoice && (
          <Alert
            type="info"
            showIcon
            message={`A fatura ${invoice.invoiceNumber ?? ""} fica associada e paga em numerário, na data da despesa.`}
          />
        )}

        {hasInvoice && (
          <Alert
            type="info"
            showIcon
            message={`Esta despesa tem a fatura ${line?.invoiceNumber ?? ""} associada: o valor não se muda sem a desassociar primeiro.`}
          />
        )}

        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "10.2px" }}>
          <div>
            <Label required hasError={!!errors.spentOn}>Data</Label>
            <Controller
              name="spentOn"
              control={control}
              render={({ field }) => (
                <DatePicker
                  value={field.value ? dayjs(field.value) : null}
                  onChange={(date) => field.onChange(date ? date.format("YYYY-MM-DD") : "")}
                  format="DD/MM/YYYY"
                  disabledDate={(d) => d && d.isAfter(dayjs(), "day")}
                  style={{ width: "100%" }}
                />
              )}
            />
            {fieldError(errors.spentOn?.message)}
          </div>
          <div>
            <Label required hasError={!!errors.amount}>Valor</Label>
            <Controller
              name="amount"
              control={control}
              render={({ field }) => (
                <InputNumber
                  value={field.value}
                  onChange={(value) => field.onChange(value ?? 0)}
                  min={0}
                  precision={2}
                  decimalSeparator=","
                  addonAfter="€"
                  disabled={hasInvoice || invoice !== null}
                  style={{ width: "100%" }}
                />
              )}
            />
            {fieldError(errors.amount?.message)}
          </div>
        </div>

        <div>
          <Label required hasError={!!errors.description}>Descrição</Label>
          <Controller
            name="description"
            control={control}
            render={({ field }) => (
              <Input {...field} maxLength={500} placeholder="Ex.: Presença PSP, gasóleo da carrinha" />
            )}
          />
          {fieldError(errors.description?.message)}
        </div>

        <div>
          <Label>Obra</Label>
          <Controller
            name="enterpriseId"
            control={control}
            render={({ field }) => (
              <Select
                value={field.value}
                onChange={(value: string) => {
                  field.onChange(value);
                  setValue("budgetId", "", { shouldValidate: true });
                }}
                showSearch
                optionFilterProp="label"
                disabled={projectLocked}
                style={{ width: "100%" }}
                options={enterpriseOptions}
              />
            )}
          />
        </div>

        {needsLot && (
          <div>
            <Label required>Lote</Label>
            <Controller
              name="budgetId"
              control={control}
              render={({ field }) => (
                <Select
                  value={field.value || undefined}
                  onChange={field.onChange}
                  placeholder="Escolher lote"
                  disabled={lotLocked}
                  style={{ width: "100%" }}
                  options={lots.map((lot) => ({ value: lot.id, label: lot.name }))}
                />
              )}
            />
          </div>
        )}
      </div>
    </Drawer>
  );
}
