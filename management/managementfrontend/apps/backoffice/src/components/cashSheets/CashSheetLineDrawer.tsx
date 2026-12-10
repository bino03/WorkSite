import { useEffect, useMemo } from "react";
import { Controller, useForm, useWatch } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Alert, Button, DatePicker, Drawer, Input, InputNumber, Select, Space, Typography } from "antd";
import dayjs from "dayjs";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { addCashSheetLine, updateCashSheetLine } from "@/services/cashSheetService";
import type { BackupEnterpriseOption } from "@/services/enterpriseService";
import type { CashSheetDetail, CashSheetLine } from "@/types/cashSheet";
import Label from "@/components/common/Label";
import { CashSheetLineSchema, type CashSheetLineForm } from "./cashSheetFormSchemas";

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
 */
export function CashSheetLineDrawer({ open, sheetId, line, enterprises, onClose, onSaved }: Props) {
  const {
    control,
    handleSubmit,
    reset,
    setValue,
    formState: { errors, isValid, isSubmitting },
  } = useForm<CashSheetLineForm>({
    resolver: zodResolver(CashSheetLineSchema),
    mode: "onChange",
    defaultValues: initialValues(line),
  });

  useEffect(() => {
    if (open) reset(initialValues(line));
  }, [open, line, reset]);

  const enterpriseId = useWatch({ control, name: "enterpriseId" });
  const budgetId = useWatch({ control, name: "budgetId" });
  const lots = useMemo(
    () => enterprises.find((e) => e.id === enterpriseId)?.lots ?? [],
    [enterprises, enterpriseId],
  );
  const needsLot = lots.length > 1;
  const hasInvoice = line?.invoiceId != null;

  const onSubmit = handleSubmit(async (values) => {
    const payload = {
      spentOn: values.spentOn,
      description: values.description,
      enterpriseId: values.enterpriseId || null,
      budgetId: needsLot && values.budgetId ? values.budgetId : null,
      amount: values.amount,
    };
    try {
      const saved = line
        ? await updateCashSheetLine(sheetId, line.id, payload)
        : await addCashSheetLine(sheetId, payload);
      notificationService.success(line ? "Despesa atualizada." : "Despesa lançada.");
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
      width={600}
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
            {line ? "Guardar" : "Lançar"}
          </Button>
        </Space>
      }
    >
      <div style={{ display: "flex", flexDirection: "column", gap: "13.6px" }}>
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
                  disabled={hasInvoice}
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
                style={{ width: "100%" }}
                options={[
                  { value: COMPANY, label: "Vilatro (despesa da empresa)" },
                  ...enterprises.map((e) => ({ value: e.id, label: e.isTest ? `${e.name} (teste)` : e.name })),
                ]}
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
