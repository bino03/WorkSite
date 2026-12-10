import { useEffect } from "react";
import { Controller, useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Button, DatePicker, Drawer, Input, InputNumber, Select, Space, Typography } from "antd";
import { useTranslation } from "react-i18next";
import dayjs from "dayjs";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { addCashSheetTopUp } from "@/services/cashSheetService";
import type { CashSheetDetail } from "@/types/cashSheet";
import Label from "@/components/common/Label";
import { CASH_TOP_UP_METHODS, CashSheetTopUpSchema, type CashSheetTopUpForm } from "./cashSheetFormSchemas";

const { Text } = Typography;

interface Props {
  open: boolean;
  sheetId: string;
  onClose: () => void;
  onSaved: (sheet: CashSheetDetail) => void;
}

const empty = (): CashSheetTopUpForm => ({
  receivedOn: dayjs().format("YYYY-MM-DD"),
  method: "NUMERARIO",
  amount: 0,
  bank: "",
  reference: "",
  notes: "",
});

/**
 * Dinheiro entregue ao gestor — a entrega inicial ou a "Reposição de caixa" do papel (Numerário ·
 * Transf. Bancária · Outro, Banco, Número). Não se edita: apaga-se e lança-se outra vez.
 */
export function CashTopUpDrawer({ open, sheetId, onClose, onSaved }: Props) {
  const { t } = useTranslation();
  const {
    control,
    handleSubmit,
    reset,
    formState: { errors, isValid, isSubmitting },
  } = useForm<CashSheetTopUpForm>({
    resolver: zodResolver(CashSheetTopUpSchema),
    mode: "onChange",
    defaultValues: empty(),
  });

  useEffect(() => {
    if (open) reset(empty());
  }, [open, reset]);

  const onSubmit = handleSubmit(async (values) => {
    try {
      const saved = await addCashSheetTopUp(sheetId, {
        receivedOn: values.receivedOn,
        method: values.method,
        amount: values.amount,
        bank: values.bank || null,
        reference: values.reference || null,
        notes: values.notes || null,
      });
      notificationService.success("Entrada registada.");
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
      title="Entrada de dinheiro"
      open={open}
      onClose={onClose}
      width={600}
      destroyOnClose
      footer={
        <Space style={{ display: "flex", justifyContent: "flex-end" }}>
          <Button onClick={onClose} disabled={isSubmitting}>
            Cancelar
          </Button>
          <Button type="primary" onClick={onSubmit} loading={isSubmitting} disabled={!isValid}>
            Registar
          </Button>
        </Space>
      }
    >
      <div style={{ display: "flex", flexDirection: "column", gap: "13.6px" }}>
        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "10.2px" }}>
          <div>
            <Label required hasError={!!errors.receivedOn}>Data</Label>
            <Controller
              name="receivedOn"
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
            {fieldError(errors.receivedOn?.message)}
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
                  style={{ width: "100%" }}
                />
              )}
            />
            {fieldError(errors.amount?.message)}
          </div>
        </div>

        <div>
          <Label required>Método</Label>
          <Controller
            name="method"
            control={control}
            render={({ field }) => (
              <Select
                {...field}
                style={{ width: "100%" }}
                options={CASH_TOP_UP_METHODS.map((m) => ({ value: m, label: t(`invoices.payment.method.${m}`) }))}
              />
            )}
          />
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: "10.2px" }}>
          <div>
            <Label hasError={!!errors.bank}>Banco</Label>
            <Controller
              name="bank"
              control={control}
              render={({ field }) => <Input {...field} maxLength={120} placeholder="Ex.: ABANCA" />}
            />
            {fieldError(errors.bank?.message)}
          </div>
          <div>
            <Label hasError={!!errors.reference}>Número</Label>
            <Controller
              name="reference"
              control={control}
              render={({ field }) => <Input {...field} maxLength={120} placeholder="Nº do cheque ou da transferência" />}
            />
            {fieldError(errors.reference?.message)}
          </div>
        </div>

        <div>
          <Label hasError={!!errors.notes}>Notas</Label>
          <Controller
            name="notes"
            control={control}
            render={({ field }) => <Input.TextArea {...field} rows={2} maxLength={1000} />}
          />
          {fieldError(errors.notes?.message)}
        </div>
      </div>
    </Drawer>
  );
}
