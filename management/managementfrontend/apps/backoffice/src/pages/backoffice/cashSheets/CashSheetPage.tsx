import { useCallback, useEffect, useMemo, useState } from "react";
import type { FC } from "react";
import { Link, useParams } from "react-router-dom";
import { Button, Empty, InputNumber, Modal, Space, Spin, Table } from "antd";
import type { ColumnsType } from "antd/es/table";
import { useTranslation } from "react-i18next";
import { DeleteOutlined, EditOutlined, LockOutlined, PlusOutlined, PrinterOutlined, UnlockOutlined } from "@ant-design/icons";

import {
  closeCashSheet,
  deleteCashSheetLine,
  deleteCashSheetTopUp,
  getCashSheet,
  patchCashSheet,
  reopenCashSheet,
  unlinkInvoice,
} from "@/services/cashSheetService";
import { listEnterprisesForBackup, type BackupEnterpriseOption } from "@/services/enterpriseService";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { useConfirm } from "@/context/ConfirmDialogContext";
import { formatCurrency, formatDate, formatDateTime } from "@/utils/formatters";
import {
  lineProjectLabel,
  periodLabel,
  type CashSheetDetail,
  type CashSheetLine,
  type CashSheetTopUp,
} from "@/types/cashSheet";
import { CashSheetStatusTag } from "@/components/cashSheets/CashSheetStatusTag";
import { CashSheetLineDrawer } from "@/components/cashSheets/CashSheetLineDrawer";
import { CashTopUpDrawer } from "@/components/cashSheets/CashTopUpDrawer";
import { LinkInvoiceModal } from "@/components/cashSheets/LinkInvoiceModal";
import { CashSheetLineContextMenu, type LineMenuState } from "@/components/cashSheets/CashSheetLineContextMenu";

const money = { fontFamily: "var(--ind-font-heading)", fontWeight: 600 } as const;

function Figure({ label, value, strong }: { label: string; value: number; strong?: boolean }) {
  return (
    <div className="ind-card" style={{ padding: "10.2px 13.6px", minWidth: 150 }}>
      <div className="ind-card-kicker">{label}</div>
      <div style={{ ...money, fontSize: strong ? 20 : 16 }}>{formatCurrency(value)}</div>
    </div>
  );
}

/**
 * Uma folha de caixa: cabeçalho com o saldo ao vivo, despesas (botão direito: editar, associar
 * fatura, apagar) e entradas de dinheiro. Fechar grava o saldo, que passa a ser o transporte da
 * folha seguinte. A fatura associa-se mesmo com a folha fechada.
 */
const CashSheetPage: FC = () => {
  const { id = "" } = useParams<{ id: string }>();
  const { t } = useTranslation();
  const confirm = useConfirm();

  const [sheet, setSheet] = useState<CashSheetDetail | null>(null);
  const [loading, setLoading] = useState(false);
  const [enterprises, setEnterprises] = useState<BackupEnterpriseOption[]>([]);
  const [lineDrawer, setLineDrawer] = useState<{ open: boolean; line: CashSheetLine | null }>({ open: false, line: null });
  const [topUpOpen, setTopUpOpen] = useState(false);
  const [linkLine, setLinkLine] = useState<CashSheetLine | null>(null);
  const [menu, setMenu] = useState<LineMenuState | null>(null);
  const [openingEdit, setOpeningEdit] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      setSheet(await getCashSheet(id));
    } catch (error) {
      ErrorHandler.handle(error);
    } finally {
      setLoading(false);
    }
  }, [id]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    listEnterprisesForBackup().then(setEnterprises).catch(ErrorHandler.handle);
  }, []);

  /** Corre uma escrita que devolve a folha inteira, e mostra-a. */
  const run = async (action: () => Promise<CashSheetDetail>, success: string) => {
    try {
      setSheet(await action());
      notificationService.success(success);
    } catch (error) {
      ErrorHandler.handle(error);
    }
  };

  const summary = sheet?.summary;
  const isOpen = summary?.status === "OPEN";

  const handleClose = () =>
    confirm({
      title: "Fechar folha",
      message: `Fechar a ${summary?.label}? O saldo (${formatCurrency(summary?.balance)}) fica gravado e passa a ser o transporte da próxima folha. Despesas e entradas deixam de se mudar; a fatura ainda se associa.`,
      actionLabel: "Fechar folha",
      onConfirm: () => run(() => closeCashSheet(id), "Folha fechada."),
    });

  const handleReopen = () =>
    confirm({
      title: "Reabrir folha",
      message: `Reabrir a ${summary?.label}? O saldo gravado apaga-se até a voltar a fechar.`,
      actionLabel: "Reabrir",
      onConfirm: () => run(() => reopenCashSheet(id), "Folha reaberta."),
    });

  const handleDeleteLine = (line: CashSheetLine) =>
    confirm({
      message: line.invoiceId
        ? `Apagar a despesa "${line.description}"? A fatura ${line.invoiceNumber ?? ""} é desassociada e volta a ficar por pagar.`
        : `Apagar a despesa "${line.description}"?`,
      onConfirm: () => run(() => deleteCashSheetLine(id, line.id), "Despesa apagada."),
    });

  const handleUnlink = (line: CashSheetLine) =>
    confirm({
      title: "Desassociar fatura",
      message: `Desassociar a fatura ${line.invoiceNumber ?? ""} desta despesa? O pagamento que a folha registou é apagado e a fatura volta a ficar por pagar.`,
      actionLabel: "Desassociar",
      onConfirm: () => run(() => unlinkInvoice(id, line.id), "Fatura desassociada."),
    });

  const handleDeleteTopUp = (topUp: CashSheetTopUp) =>
    confirm({
      message: `Apagar a entrada de ${formatCurrency(topUp.amount)} de ${formatDate(topUp.receivedOn)}?`,
      onConfirm: () => run(() => deleteCashSheetTopUp(id, topUp.id), "Entrada apagada."),
    });

  const saveOpening = async () => {
    if (openingEdit === null) return;
    await run(() => patchCashSheet(id, { openingBalance: openingEdit }), "Transporte atualizado.");
    setOpeningEdit(null);
  };

  const lineColumns = useMemo<ColumnsType<CashSheetLine>>(
    () => [
      { title: "Data", dataIndex: "spentOn", width: 110, render: (v: string) => formatDate(v) },
      {
        title: "Nº fatura",
        dataIndex: "invoiceNumber",
        width: 140,
        render: (v: string | null) => v ?? <span style={{ opacity: 0.5 }}>—</span>,
      },
      { title: "Descrição", dataIndex: "description" },
      { title: "Obra", key: "project", render: (_, line) => lineProjectLabel(line) },
      {
        title: "Valor",
        dataIndex: "amount",
        align: "right",
        width: 120,
        render: (v: number) => <span style={money}>{formatCurrency(v)}</span>,
      },
    ],
    [],
  );

  const topUpColumns = useMemo<ColumnsType<CashSheetTopUp>>(
    () => [
      { title: "Data", dataIndex: "receivedOn", width: 110, render: (v: string) => formatDate(v) },
      { title: "Método", dataIndex: "method", render: (m: string) => t(`invoices.payment.method.${m}`) },
      { title: "Banco", dataIndex: "bank", render: (v: string | null) => v ?? "—" },
      { title: "Número", dataIndex: "reference", render: (v: string | null) => v ?? "—" },
      {
        title: "Valor",
        dataIndex: "amount",
        align: "right",
        width: 120,
        render: (v: number) => <span style={money}>{formatCurrency(v)}</span>,
      },
      ...(isOpen
        ? [
            {
              key: "actions",
              width: 48,
              render: (_: unknown, topUp: CashSheetTopUp) => (
                <Button
                  type="text"
                  size="small"
                  danger
                  icon={<DeleteOutlined />}
                  aria-label="Apagar entrada"
                  onClick={() => handleDeleteTopUp(topUp)}
                />
              ),
            },
          ]
        : []),
    ],
    // eslint-disable-next-line react-hooks/exhaustive-deps -- handleDeleteTopUp só depende de id/confirm
    [t, isOpen, id],
  );

  if (!sheet || !summary) {
    return <Spin spinning={loading}><div style={{ minHeight: 200 }} /></Spin>;
  }

  return (
    <div>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-end", marginBottom: "20.4px" }}>
        <div>
          <h6 style={{ color: "var(--ind-accent-700)" }}>
            <Link to="/backoffice/cash-sheets" style={{ color: "inherit" }}>Folhas de caixa</Link>
          </h6>
          <h1 style={{ margin: 0 }}>
            {summary.label} <CashSheetStatusTag status={summary.status} />
          </h1>
          <div className="ind-card-meta" style={{ marginTop: 4 }}>
            Gestor: {summary.managerName ?? "—"} · Período: {periodLabel(summary)}
            {sheet.closedByName && summary.closedAt && (
              <> · Verificou: {sheet.closedByName}, {formatDateTime(summary.closedAt)}</>
            )}
          </div>
        </div>
        <Space>
          <Button
            icon={<PrinterOutlined />}
            onClick={() => window.open(`/print/cash-sheets/${id}?print=1`, "_blank", "noopener")}
          >
            Imprimir
          </Button>
          {isOpen && (
            <Button type="primary" icon={<LockOutlined />} onClick={handleClose}>
              Fechar folha
            </Button>
          )}
          {!isOpen && sheet.last && (
            <Button icon={<UnlockOutlined />} onClick={handleReopen}>
              Reabrir
            </Button>
          )}
        </Space>
      </div>

      <Spin spinning={loading}>
        <div style={{ display: "flex", gap: "10.2px", flexWrap: "wrap", marginBottom: "20.4px" }}>
          <div style={{ position: "relative" }}>
            <Figure label="Transporte" value={summary.openingBalance} />
            {sheet.first && isOpen && (
              <Button
                type="text"
                size="small"
                icon={<EditOutlined />}
                aria-label="Editar transporte"
                onClick={() => setOpeningEdit(summary.openingBalance)}
                style={{ position: "absolute", top: 4, right: 4 }}
              />
            )}
          </div>
          <Figure label="Entradas" value={summary.totalTopUps} />
          <Figure label="Despesas" value={summary.totalExpenses} />
          <Figure label={isOpen ? "Saldo" : "Saldo a transportar"} value={summary.balance} strong />
        </div>

        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "10.2px" }}>
          <h2 style={{ margin: 0 }}>Despesas</h2>
          {isOpen && (
            <Button icon={<PlusOutlined />} onClick={() => setLineDrawer({ open: true, line: null })}>
              Nova despesa
            </Button>
          )}
        </div>
        <p className="ind-card-meta" style={{ margin: "0 0 6.8px" }}>
          Botão direito numa despesa para {isOpen ? "editar, associar a fatura ou apagar" : "associar ou desassociar a fatura"}.
        </p>
        <div style={{ borderTop: "1px solid var(--ind-color-divider)", marginBottom: "27.2px" }}>
          <Table<CashSheetLine>
            rowKey="id"
            size="small"
            columns={lineColumns}
            dataSource={sheet.lines}
            pagination={false}
            onRow={(line) => ({
              onContextMenu: (e) => {
                e.preventDefault();
                setMenu({ x: e.clientX, y: e.clientY, line });
              },
            })}
            locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Ainda sem despesas." /> }}
          />
        </div>

        <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "10.2px" }}>
          <h2 style={{ margin: 0 }}>Entradas de dinheiro</h2>
          {isOpen && (
            <Button icon={<PlusOutlined />} onClick={() => setTopUpOpen(true)}>
              Nova entrada
            </Button>
          )}
        </div>
        <div style={{ borderTop: "1px solid var(--ind-color-divider)" }}>
          <Table<CashSheetTopUp>
            rowKey="id"
            size="small"
            columns={topUpColumns}
            dataSource={sheet.topUps}
            pagination={false}
            locale={{ emptyText: <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Ainda sem entradas." /> }}
          />
        </div>
      </Spin>

      <CashSheetLineContextMenu
        state={menu}
        sheetOpen={isOpen}
        onClose={() => setMenu(null)}
        onEdit={(line) => setLineDrawer({ open: true, line })}
        onLink={setLinkLine}
        onUnlink={handleUnlink}
        onDelete={handleDeleteLine}
      />

      <CashSheetLineDrawer
        open={lineDrawer.open}
        sheetId={id}
        line={lineDrawer.line}
        enterprises={enterprises}
        onClose={() => setLineDrawer({ open: false, line: null })}
        onSaved={setSheet}
      />

      <CashTopUpDrawer open={topUpOpen} sheetId={id} onClose={() => setTopUpOpen(false)} onSaved={setSheet} />

      <LinkInvoiceModal
        sheetId={id}
        line={linkLine}
        managerName={summary.managerName}
        onClose={() => setLinkLine(null)}
        onLinked={setSheet}
      />

      <Modal
        title="Transporte"
        open={openingEdit !== null}
        onCancel={() => setOpeningEdit(null)}
        onOk={saveOpening}
        okText="Guardar"
        cancelText="Cancelar"
        destroyOnClose
      >
        <p className="ind-card-meta" style={{ marginTop: 0 }}>
          O dinheiro que o gestor já tinha antes da primeira folha. As folhas seguintes herdam o saldo
          da anterior. Pode ser negativo se o gestor adiantou dinheiro dele.
        </p>
        <InputNumber
          value={openingEdit}
          onChange={(value) => setOpeningEdit(value ?? 0)}
          precision={2}
          decimalSeparator=","
          addonAfter="€"
          max={999_999_999_999.99}
          min={-999_999_999_999.99}
          style={{ width: "100%" }}
        />
      </Modal>
    </div>
  );
};

export default CashSheetPage;
