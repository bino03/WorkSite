import { useCallback, useEffect, useMemo, useState } from "react";
import type { FC } from "react";
import { useNavigate } from "react-router-dom";
import { Button, Empty, Table } from "antd";
import type { ColumnsType } from "antd/es/table";
import { PlusOutlined } from "@ant-design/icons";

import { listCashSheets } from "@/services/cashSheetService";
import { listSiteManagers, type Employee } from "@/services/profileService";
import { ErrorHandler } from "@/errors/errorHandler";
import { formatCurrency } from "@/utils/formatters";
import { periodLabel, type CashSheetStatus, type CashSheetSummary } from "@/types/cashSheet";
import { NewCashSheetModal } from "@/components/cashSheets/NewCashSheetModal";
import { CashSheetStatusTag } from "@/components/cashSheets/CashSheetStatusTag";

const SELECT_STYLE = {
  maxWidth: 220,
  minHeight: 36,
  padding: "6px 10px",
  background: "var(--ind-color-surface)",
  border: "1px solid var(--ind-color-divider)",
  color: "var(--ind-color-text)",
} as const;

const money = { fontFamily: "var(--ind-font-heading)", fontWeight: 600 } as const;

/**
 * "Folhas de caixa" — as folhas de despesas dos gestores de obra (notes/roadmap/folha-de-caixa.md).
 * Só ADMIN: a entrada está no menu da conta e o backend recusa as outras roles.
 */
const CashSheetsPage: FC = () => {
  const navigate = useNavigate();
  const [sheets, setSheets] = useState<CashSheetSummary[]>([]);
  const [managers, setManagers] = useState<Employee[]>([]);
  const [managerId, setManagerId] = useState("");
  const [status, setStatus] = useState<CashSheetStatus | "">("");
  const [loading, setLoading] = useState(false);
  const [newOpen, setNewOpen] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setSheets(await listCashSheets({ managerId: managerId || undefined, status: status || undefined }));
    } catch (error) {
      ErrorHandler.handle(error);
    } finally {
      setLoading(false);
    }
  }, [managerId, status]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    listSiteManagers().then(setManagers).catch(ErrorHandler.handle);
  }, []);

  const columns = useMemo<ColumnsType<CashSheetSummary>>(
    () => [
      {
        title: "Nº",
        dataIndex: "label",
        render: (label: string) => <span style={money}>{label}</span>,
      },
      { title: "Gestor", dataIndex: "managerName", render: (name: string | null) => name ?? "—" },
      { title: "Período", key: "period", render: (_, sheet) => periodLabel(sheet) },
      { title: "Transporte", dataIndex: "openingBalance", align: "right", render: (v: number) => formatCurrency(v) },
      { title: "Entradas", dataIndex: "totalTopUps", align: "right", render: (v: number) => formatCurrency(v) },
      { title: "Despesas", dataIndex: "totalExpenses", align: "right", render: (v: number) => formatCurrency(v) },
      {
        title: "Saldo",
        dataIndex: "balance",
        align: "right",
        render: (v: number) => <span style={money}>{formatCurrency(v)}</span>,
      },
      {
        title: "Estado",
        dataIndex: "status",
        render: (s: CashSheetStatus) => <CashSheetStatusTag status={s} />,
      },
    ],
    [],
  );

  const filtered = managerId !== "" || status !== "";

  return (
    <div>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-end", marginBottom: "20.4px" }}>
        <div>
          <h6 style={{ color: "var(--ind-accent-700)" }}>Gestão</h6>
          <h1 style={{ margin: 0 }}>Folhas de caixa</h1>
        </div>
        <Button type="primary" icon={<PlusOutlined />} onClick={() => setNewOpen(true)}>
          Nova folha
        </Button>
      </div>

      <div style={{ display: "flex", gap: "10.2px", alignItems: "center", marginBottom: "13.6px" }}>
        <select value={managerId} onChange={(e) => setManagerId(e.target.value)} style={SELECT_STYLE}>
          <option value="">Todos os gestores</option>
          {managers.map((m) => (
            <option key={m.id} value={m.id}>{m.name}</option>
          ))}
        </select>
        <select
          value={status}
          onChange={(e) => setStatus(e.target.value as CashSheetStatus | "")}
          style={SELECT_STYLE}
        >
          <option value="">Todos os estados</option>
          <option value="OPEN">Abertas</option>
          <option value="CLOSED">Fechadas</option>
        </select>
        <Button
          onClick={() => {
            setManagerId("");
            setStatus("");
          }}
        >
          Limpar
        </Button>
      </div>

      <div style={{ borderTop: "1px solid var(--ind-color-divider)" }}>
        <Table<CashSheetSummary>
          rowKey="id"
          columns={columns}
          dataSource={sheets}
          loading={loading}
          pagination={false}
          onRow={(sheet) => ({
            onClick: () => navigate(`/backoffice/cash-sheets/${sheet.id}`),
            style: { cursor: "pointer" },
          })}
          locale={{
            emptyText: (
              <Empty
                image={Empty.PRESENTED_IMAGE_SIMPLE}
                description={
                  filtered
                    ? "Nenhuma folha com estes filtros."
                    : "Ainda não há folhas de caixa — abra a primeira com \"Nova folha\"."
                }
              />
            ),
          }}
        />
      </div>

      <NewCashSheetModal
        open={newOpen}
        onClose={() => setNewOpen(false)}
        onOpened={(sheet) => navigate(`/backoffice/cash-sheets/${sheet.summary.id}`)}
      />
    </div>
  );
};

export default CashSheetsPage;
