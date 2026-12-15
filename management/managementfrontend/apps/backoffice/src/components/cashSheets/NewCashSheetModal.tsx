import { useEffect, useState } from "react";
import { Button, Modal, Select } from "antd";
import { PlusOutlined } from "@ant-design/icons";
import { ErrorHandler } from "@/errors/errorHandler";
import { listSiteManagers, type Employee } from "@/services/profileService";
import { openCashSheet } from "@/services/cashSheetService";
import type { CashSheetDetail } from "@/types/cashSheet";
import Label from "@/components/common/Label";
import { NewSiteManagerDrawer } from "./NewSiteManagerDrawer";

interface Props {
  open: boolean;
  onClose: () => void;
  onOpened: (sheet: CashSheetDetail) => void;
}

/**
 * "Nova folha": escolhe o gestor e abre a próxima folha dele. O nº e o transporte decide-os o
 * backend (último nº do ano + 1; saldo gravado da última folha). Sem gestores, cria-se um aqui.
 */
export function NewCashSheetModal({ open, onClose, onOpened }: Props) {
  const [managers, setManagers] = useState<Employee[]>([]);
  const [managerId, setManagerId] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [newManagerOpen, setNewManagerOpen] = useState(false);

  useEffect(() => {
    if (!open) return;
    setManagerId(null);
    setLoading(true);
    listSiteManagers()
      .then((list) => {
        setManagers(list);
        if (list.length === 1) setManagerId(list[0].id);
      })
      .catch(ErrorHandler.handle)
      .finally(() => setLoading(false));
  }, [open]);

  const handleOk = async () => {
    if (!managerId) return;
    setSubmitting(true);
    try {
      onOpened(await openCashSheet(managerId));
      onClose();
    } catch (error) {
      ErrorHandler.handle(error);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <>
      <Modal
        title="Nova folha de caixa"
        open={open}
        onCancel={onClose}
        onOk={handleOk}
        okText="Abrir folha"
        cancelText="Cancelar"
        okButtonProps={{ disabled: !managerId, loading: submitting }}
        destroyOnClose
      >
        <div style={{ display: "flex", flexDirection: "column", gap: "13.6px" }}>
          <div>
            <Label required>Gestor de obra</Label>
            <Select
              style={{ width: "100%" }}
              loading={loading}
              value={managerId ?? undefined}
              onChange={setManagerId}
              placeholder={managers.length === 0 && !loading ? "Ainda não há gestores de obra" : "Escolher gestor"}
              options={managers.map((m) => ({ value: m.id, label: m.name }))}
              showSearch
              optionFilterProp="label"
            />
          </div>
          <div>
            <Button icon={<PlusOutlined />} onClick={() => setNewManagerOpen(true)}>
              Novo gestor de obra
            </Button>
          </div>
          <p className="ind-card-meta" style={{ margin: 0 }}>
            O nº da folha e o transporte vêm da última folha do gestor. Um gestor só tem uma folha
            aberta de cada vez.
          </p>
        </div>
      </Modal>

      <NewSiteManagerDrawer
        open={newManagerOpen}
        onClose={() => setNewManagerOpen(false)}
        onCreated={(created) => {
          setManagers((prev) => [...prev, created].sort((a, b) => a.name.localeCompare(b.name)));
          setManagerId(created.id);
        }}
      />
    </>
  );
}
