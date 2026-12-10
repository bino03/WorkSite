import { Dropdown } from "antd";
import type { MenuProps } from "antd";
import { DeleteOutlined, DisconnectOutlined, EditOutlined, LinkOutlined } from "@ant-design/icons";
import type { CashSheetLine } from "@/types/cashSheet";

export interface LineMenuState {
  x: number;
  y: number;
  line: CashSheetLine;
}

interface Props {
  state: LineMenuState | null;
  /** Folha aberta: edita-se e apaga-se. Fechada: só se associa/desassocia a fatura. */
  sheetOpen: boolean;
  onClose: () => void;
  onEdit: (line: CashSheetLine) => void;
  onLink: (line: CashSheetLine) => void;
  onUnlink: (line: CashSheetLine) => void;
  onDelete: (line: CashSheetLine) => void;
}

/**
 * Menu de contexto (botão direito) de uma despesa — o padrão das listas com várias ações por linha
 * (ver `EmployeeContextMenu`), mas sobre o `Dropdown` do AntD: hover e cores vêm do tema.
 */
export function CashSheetLineContextMenu({ state, sheetOpen, onClose, onEdit, onLink, onUnlink, onDelete }: Props) {
  if (!state) return null;
  const { line } = state;
  const hasInvoice = line.invoiceId !== null;

  const items: MenuProps["items"] = [
    ...(sheetOpen ? [{ key: "edit", icon: <EditOutlined />, label: "Editar" }] : []),
    hasInvoice
      ? { key: "unlink", icon: <DisconnectOutlined />, label: `Desassociar ${line.invoiceNumber ?? "fatura"}` }
      : { key: "link", icon: <LinkOutlined />, label: "Associar fatura" },
    ...(sheetOpen
      ? [{ type: "divider" as const }, { key: "delete", icon: <DeleteOutlined />, label: "Apagar", danger: true }]
      : []),
  ];

  const handlers: Record<string, (l: CashSheetLine) => void> = {
    edit: onEdit,
    link: onLink,
    unlink: onUnlink,
    delete: onDelete,
  };

  return (
    <Dropdown
      open
      onOpenChange={(open) => !open && onClose()}
      menu={{
        items,
        onClick: ({ key }) => {
          onClose();
          handlers[key]?.(line);
        },
      }}
    >
      <div style={{ position: "fixed", left: state.x, top: state.y, width: 1, height: 1 }} />
    </Dropdown>
  );
}
