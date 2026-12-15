import type { CashSheetStatus } from "@/types/cashSheet";

export function CashSheetStatusTag({ status }: { status: CashSheetStatus }) {
  return (
    <span className={`ind-tag ${status === "OPEN" ? "ind-tag-accent" : "ind-tag-neutral"}`}>
      {status === "OPEN" ? "Aberta" : "Fechada"}
    </span>
  );
}
