import { useEffect, useState } from "react";
import { Empty, Modal, Table } from "antd";
import { ErrorHandler } from "@/errors/errorHandler";
import { notificationService } from "@/services/general/notificationService";
import { linkInvoice, listInvoiceCandidates } from "@/services/cashSheetService";
import { formatCurrency, formatDate } from "@/utils/formatters";
import { projectLabel, type CashSheetDetail, type CashSheetInvoiceCandidate, type CashSheetLine } from "@/types/cashSheet";

interface Props {
  sheetId: string;
  /** A despesa a que se associa; nulo = fechado. */
  line: CashSheetLine | null;
  managerName: string | null;
  onClose: () => void;
  onLinked: (sheet: CashSheetDetail) => void;
}

/**
 * Associar a fatura que chegou a uma despesa — e pagá-la. As candidatas têm o líquido igual ao
 * valor da despesa, não têm pagamentos nem outra despesa; podem ser de qualquer obra (as da obra
 * da despesa vêm primeiro) ou ainda sem obra.
 */
export function LinkInvoiceModal({ sheetId, line, managerName, onClose, onLinked }: Props) {
  const [candidates, setCandidates] = useState<CashSheetInvoiceCandidate[]>([]);
  const [selected, setSelected] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (!line) return;
    setSelected(null);
    setCandidates([]);
    setLoading(true);
    listInvoiceCandidates(sheetId, line.id)
      .then((list) => {
        setCandidates(list);
        if (list.length === 1) setSelected(list[0].invoiceId);
      })
      .catch(ErrorHandler.handle)
      .finally(() => setLoading(false));
  }, [sheetId, line]);

  const handleOk = async () => {
    if (!line || !selected) return;
    setSubmitting(true);
    try {
      onLinked(await linkInvoice(sheetId, line.id, selected));
      notificationService.success("Fatura associada e paga.");
      onClose();
    } catch (error) {
      ErrorHandler.handle(error);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Modal
      title="Associar fatura"
      open={line !== null}
      onCancel={onClose}
      onOk={handleOk}
      okText="Associar e pagar"
      cancelText="Cancelar"
      okButtonProps={{ disabled: !selected, loading: submitting }}
      width={820}
      destroyOnClose
    >
      {line && (
        <p className="ind-card-meta" style={{ marginTop: 0 }}>
          {line.description} · {formatDate(line.spentOn)} · <strong>{formatCurrency(line.amount)}</strong>.
          A fatura fica paga em numerário nessa data, com a nota "Pago por {managerName ?? "gestor de obra"}".
        </p>
      )}
      <Table<CashSheetInvoiceCandidate>
        rowKey="invoiceId"
        size="small"
        loading={loading}
        dataSource={candidates}
        pagination={false}
        scroll={{ y: 360 }}
        rowSelection={{
          type: "radio",
          selectedRowKeys: selected ? [selected] : [],
          onChange: (keys) => setSelected((keys[0] as string) ?? null),
        }}
        onRow={(c) => ({ onClick: () => setSelected(c.invoiceId), style: { cursor: "pointer" } })}
        columns={[
          { title: "Nº", dataIndex: "invoiceNumber", render: (v: string | null) => v ?? "—" },
          { title: "Data", dataIndex: "invoiceDate", render: (v: string | null) => (v ? formatDate(v) : "—") },
          { title: "Fornecedor", dataIndex: "supplierName", render: (v: string | null) => v ?? "—" },
          {
            title: "Obra",
            key: "project",
            render: (_, c) =>
              c.enterpriseName ? (
                <>
                  {projectLabel(c.enterpriseName, c.budgetName)}
                  {c.sameEnterprise && (
                    <span className="ind-tag ind-tag-accent" style={{ marginLeft: 6 }}>
                      desta obra
                    </span>
                  )}
                </>
              ) : (
                <span style={{ opacity: 0.6 }}>sem obra</span>
              ),
          },
          { title: "Líquido", dataIndex: "netAmount", align: "right", render: (v: number) => formatCurrency(v) },
        ]}
        locale={{
          emptyText: (
            <Empty
              image={Empty.PRESENTED_IMAGE_SIMPLE}
              description="Nenhuma fatura por pagar com este valor. Carregue-a primeiro nas faturas."
            />
          ),
        }}
      />
    </Modal>
  );
}
