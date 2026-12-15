import { useEffect } from "react";
import { Controller, useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { Button, Drawer, Input, Space, Typography } from "antd";
import { useTranslation } from "react-i18next";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { createSiteManager, type Employee } from "@/services/profileService";
import Label from "@/components/common/Label";
import { SiteManagerFormSchema, type SiteManagerForm } from "./siteManagerFormSchema";

const { Text } = Typography;

interface Props {
  open: boolean;
  onClose: () => void;
  onCreated: (manager: Employee) => void;
}

const EMPTY: SiteManagerForm = { name: "", phoneNumber: "" };

/**
 * Cria um gestor de obra: um perfil sem conta (não entra na app), dono das folhas de caixa.
 * Não tem email nem password — quando o gestor passar a entrar, liga-se a conta a este perfil.
 */
export function NewSiteManagerDrawer({ open, onClose, onCreated }: Props) {
  const { t } = useTranslation();

  const {
    control,
    handleSubmit,
    reset,
    formState: { errors, isValid, isSubmitting },
  } = useForm<SiteManagerForm>({
    resolver: zodResolver(SiteManagerFormSchema),
    mode: "onChange",
    defaultValues: EMPTY,
  });

  useEffect(() => {
    if (open) reset(EMPTY);
  }, [open, reset]);

  const onSubmit = handleSubmit(async (values) => {
    try {
      const created = await createSiteManager({
        name: values.name,
        phoneNumber: values.phoneNumber || undefined,
      });
      notificationService.success(t("employees.siteManagerCreated"));
      onCreated(created);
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
      title="Novo gestor de obra"
      open={open}
      onClose={onClose}
      width={600}
      destroyOnClose
      footer={
        <Space style={{ display: "flex", justifyContent: "flex-end" }}>
          <Button onClick={onClose} disabled={isSubmitting}>
            {t("common.cancel")}
          </Button>
          <Button type="primary" onClick={onSubmit} loading={isSubmitting} disabled={!isValid}>
            {t("common.create")}
          </Button>
        </Space>
      }
    >
      <div style={{ display: "flex", flexDirection: "column", gap: "13.6px" }}>
        <p className="ind-card-meta" style={{ margin: 0 }}>
          O gestor de obra não tem conta: não recebe convite nem entra na app. Serve para lhe abrir
          folhas de caixa.
        </p>

        <div>
          <Label required hasError={!!errors.name}>Nome</Label>
          <Controller
            name="name"
            control={control}
            render={({ field }) => <Input {...field} maxLength={120} placeholder="Ex.: Pedro Gomes" />}
          />
          {fieldError(errors.name?.message)}
        </div>

        <div>
          <Label hasError={!!errors.phoneNumber}>Telefone</Label>
          <Controller
            name="phoneNumber"
            control={control}
            render={({ field }) => <Input {...field} maxLength={20} placeholder="+351 912 345 678" />}
          />
          {fieldError(errors.phoneNumber?.message)}
        </div>
      </div>
    </Drawer>
  );
}
