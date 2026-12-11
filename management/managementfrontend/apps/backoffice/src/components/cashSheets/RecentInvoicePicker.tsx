import { useEffect, useState } from "react";
import { Button, Empty, Table } from "antd";
import Label from "@/components/common/Label";
import { ErrorHandler } from "@/errors/errorHandler";
import { listRecentInvoices } from "@/services/cashSheetService";
import { recentInvoiceProjectLabel, type CashSheetRecentInvoice } from "@/types/cashSheet";
import { formatCurrency, formatDate } from "@/utils/formatters";

interface Props {
  selected: CashSheetRecentInvoice | null;
  /** Nulo = retirar a fatura escolhida. */
  onSelect: (invoice: CashSheetRecentInvoice | null) => void;
  disabled?: boolean;
}

/**
 * As últimas faturas carregadas que ainda se podem associar (por pagar, sem outra despesa), para
 * escolher uma ao lançar a despesa. Monta-se com o drawer: cada abertura pede a lista de novo.
 */
export function RecentInvoicePicker({ selected, onSelect, disabled }: Props) {
  const [invoices, setInvoices] = useState<CashSheetRecentInvoice[]>([]);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let cancelled = false;
    listRecentInvoices()
      .then((list) => {
        if (!cancelled) setInvoices(list);
      })
      .catch(ErrorHandler.handle)
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  return (
    <div>
      <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
        <Label>Últimas faturas carregadas (opcional)</Label>
        {selected && (
          <Button type="link" size="small" disabled={disabled} onClick={() => onSelect(null)}>
            Retirar fatura
          </Button>
        )}
      </div>
      <Table<CashSheetRecentInvoice>
        rowKey="invoiceId"
        size="small"
        loading={loading}
        dataSource={invoices}
        pagination={false}
        scroll={{ y: 220 }}
        rowSelection={{
          type: "radio",
          selectedRowKeys: selected ? [selected.invoiceId] : [],
          onChange: (_, rows) => onSelect(rows[0] ?? null),
          getCheckboxProps: () => ({ disabled }),
        }}
        onRow={(invoice) => ({
          onClick: () => {
            if (!disabled) onSelect(invoice);
          },
          style: { cursor: disabled ? "default" : "pointer" },
        })}
        columns={[
          {
            title: "Fornecedor",
            key: "supplier",
            render: (_, i) => (
              <>
                <div>{i.supplierName ?? "—"}</div>
                <div className="ind-card-meta">
                  {i.invoiceNumber ?? "sem nº"}
                  {i.invoiceDate && ` · ${formatDate(i.invoiceDate)}`}
                </div>
              </>
            ),
          },
          { title: "Obra", key: "project", render: (_, i) => recentInvoiceProjectLabel(i) },
          {
            title: "Valor",
            dataIndex: "netAmount",
            align: "right",
            width: 110,
            render: (v: number) => formatCurrency(v),
          },
        ]}
        locale={{
          emptyText: (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Nenhuma fatura por pagar para associar." />
          ),
        }}
      />
    </div>
  );
}
