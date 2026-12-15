import { useEffect, useState } from "react";
import type { FC } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import { Button, Spin } from "antd";
import { ArrowLeftOutlined, PrinterOutlined } from "@ant-design/icons";

import { getCashSheet } from "@/services/cashSheetService";
import { ErrorHandler } from "@/errors/errorHandler";
import { formatCurrency, formatDate } from "@/utils/formatters";
import { lineProjectLabel, periodLabel, type CashSheetDetail, type CashSheetTopUp } from "@/types/cashSheet";
import "./cashSheetPrint.css";

/** As três caixas do papel: Transf. Bancária, Numerário e Outro (o multibanco conta como "Outro"). */
const BOXES = [
  { label: "Numerário", matches: (m: CashSheetTopUp["method"]) => m === "NUMERARIO" },
  { label: "Transf. Bancária", matches: (m: CashSheetTopUp["method"]) => m === "TRANSFERENCIA" },
  { label: "Outro", matches: (m: CashSheetTopUp["method"]) => m === "MULTIBANCO" || m === "OUTRO" },
];

function MethodBoxes({ method }: { method: CashSheetTopUp["method"] | null }) {
  return (
    <>
      {BOXES.map((box) => (
        <span key={box.label} style={{ marginRight: 10, whiteSpace: "nowrap" }}>
          {method && box.matches(method) ? "☒" : "☐"} {box.label}
        </span>
      ))}
    </>
  );
}

/**
 * A folha de despesas para imprimir e anexar às faturas — o layout do papel (spec, fase 5). Fora
 * do shell da app. Com `?print=1` (o botão "Imprimir" da folha) abre logo o diálogo de impressão.
 *
 * Saldo = transporte − despesas; Saldo a transportar = saldo + reposições (= o saldo da folha).
 */
const CashSheetPrintPage: FC = () => {
  const { id = "" } = useParams<{ id: string }>();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const [sheet, setSheet] = useState<CashSheetDetail | null>(null);

  useEffect(() => {
    getCashSheet(id).then(setSheet).catch(ErrorHandler.handle);
  }, [id]);

  useEffect(() => {
    if (!sheet || params.get("print") !== "1") return;
    // Um tique depois de pintar, para o diálogo já ver a tabela.
    const timer = window.setTimeout(() => window.print(), 300);
    return () => window.clearTimeout(timer);
  }, [sheet, params]);

  if (!sheet) {
    return (
      <div style={{ padding: 40, textAlign: "center" }}>
        <Spin />
      </div>
    );
  }

  const { summary } = sheet;
  const saldo = summary.openingBalance - summary.totalExpenses;
  const topUps: (CashSheetTopUp | null)[] = sheet.topUps.length > 0 ? sheet.topUps : [null];

  return (
    <div className="cash-print">
      <div className="cash-print-toolbar">
        <Button icon={<ArrowLeftOutlined />} onClick={() => navigate(`/backoffice/cash-sheets/${id}`)}>
          Voltar à folha
        </Button>
        <Button type="primary" icon={<PrinterOutlined />} onClick={() => window.print()}>
          Imprimir
        </Button>
      </div>

      <div className="cash-print-head">
        <div className="cash-print-brand">Vilatro</div>
        <div className="cash-print-title">FOLHA DE DESPESAS</div>
      </div>

      <div className="cash-print-meta">
        <div>
          <strong>Gestor:</strong> {summary.managerName ?? ""}
        </div>
        <div>
          <strong>Nº</strong> {summary.label}
        </div>
        <div>
          <strong>Período:</strong> {periodLabel(summary)}
        </div>
        <div>
          <strong>Transporte:</strong> {formatCurrency(summary.openingBalance)}
        </div>
      </div>

      <table>
        <thead>
          <tr>
            <th style={{ width: "13%" }}>Data</th>
            <th style={{ width: "16%" }}>Nº fatura</th>
            <th>Descrição</th>
            <th style={{ width: "24%" }}>Obra</th>
            <th className="num" style={{ width: "13%" }}>Valor</th>
          </tr>
        </thead>
        <tbody>
          {sheet.lines.length === 0 ? (
            <tr>
              <td colSpan={5} style={{ textAlign: "center" }}>Sem despesas</td>
            </tr>
          ) : (
            sheet.lines.map((line) => (
              <tr key={line.id}>
                <td>{formatDate(line.spentOn)}</td>
                <td>{line.invoiceNumber ?? ""}</td>
                <td>{line.description}</td>
                <td>{lineProjectLabel(line)}</td>
                <td className="num">{formatCurrency(line.amount)}</td>
              </tr>
            ))
          )}
        </tbody>
      </table>

      <table className="cash-print-totals">
        <tbody>
          <tr>
            <td>Total de despesas</td>
            <td className="num">{formatCurrency(summary.totalExpenses)}</td>
          </tr>
          <tr>
            <td>Saldo</td>
            <td className="num">{formatCurrency(saldo)}</td>
          </tr>
        </tbody>
      </table>

      <div className="cash-print-section">Reposição de caixa</div>
      <table>
        <thead>
          <tr>
            <th>Método</th>
            <th style={{ width: "16%" }}>Banco</th>
            <th className="num" style={{ width: "13%" }}>Valor</th>
            <th style={{ width: "16%" }}>Número</th>
            <th style={{ width: "13%" }}>Data</th>
          </tr>
        </thead>
        <tbody>
          {topUps.map((topUp, index) => (
            <tr key={topUp?.id ?? `empty-${index}`}>
              <td>
                <MethodBoxes method={topUp?.method ?? null} />
              </td>
              <td>{topUp?.bank ?? ""}</td>
              <td className="num">{topUp ? formatCurrency(topUp.amount) : ""}</td>
              <td>{topUp?.reference ?? ""}</td>
              <td>{topUp ? formatDate(topUp.receivedOn) : ""}</td>
            </tr>
          ))}
        </tbody>
      </table>

      <table className="cash-print-totals">
        <tbody>
          <tr>
            <td>Saldo a transportar</td>
            <td className="num">{formatCurrency(summary.balance)}</td>
          </tr>
        </tbody>
      </table>

      <div className="cash-print-signatures">
        <div>
          <div className="cash-print-sign-line" />
          <div>
            <strong>Responsável:</strong> {summary.managerName ?? ""}
          </div>
          <div>Data: ____/____/________</div>
        </div>
        <div>
          <div className="cash-print-sign-line" />
          <div>
            <strong>Verificou:</strong> {sheet.closedByName ?? ""}
          </div>
          <div>Data: {summary.closedAt ? formatDate(summary.closedAt) : "____/____/________"}</div>
        </div>
      </div>
    </div>
  );
};

export default CashSheetPrintPage;
