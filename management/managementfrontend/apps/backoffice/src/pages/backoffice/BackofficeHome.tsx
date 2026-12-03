import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useTranslation } from "react-i18next";
import dayjs from "dayjs";
import { BuildOutlined, CalendarOutlined, CheckSquareOutlined, QrcodeOutlined, TeamOutlined } from "@ant-design/icons";
import { Button } from "antd";
import { useAuthContext } from "@/context/AuthContext";
import { useAuth } from "@/hooks/useAuth";
import { useClockEntryPath } from "@/hooks/useClockEntryPath";
import { taskService } from "@/services/taskService";
import api from "@/api";
import BlueprintCard from "@/components/common/BlueprintCard";
import ApprovedToPayCard from "@/components/invoices/ApprovedToPayCard";
import { normalizeSpringPage } from "@/utils/springPage";

interface Metric {
  label: string;
  value: string;
  meta: string;
}

export const BackofficeHome = () => {
  const { t } = useTranslation();
  const { user } = useAuthContext();
  const { isAdmin, isEmployee, canManageWorks, profileId } = useAuth();
  const clockPath = useClockEntryPath(isEmployee());
  const [metrics, setMetrics] = useState<Metric[]>([]);

  useEffect(() => {
    let cancelled = false;

    async function load() {
      const admin = isAdmin();
      const assigneeId = admin ? null : profileId;
      const today = dayjs().startOf("day");
      const weekFromNow = today.add(7, "day");

      try {
        // As obras só para quem as gere: um EMPLOYEE leva 403 em /enterprises desde 2026-11-20.
        const worksManager = canManageWorks();
        const [pendingRes, inProgressRes, enterprisesRes] = await Promise.all([
          taskService.list({ q: "", status: "PENDING", enterpriseId: null, assigneeId, page: 0, size: 100 }),
          taskService.list({ q: "", status: "IN_PROGRESS", enterpriseId: null, assigneeId, page: 0, size: 100 }),
          worksManager
            ? api.get<{ content: { status: string }[] }>("/enterprises", { params: { page: 0, size: 200 } })
            : Promise.resolve(null),
        ]);

        const dueSoonCount = pendingRes.content.filter(
          (task) => !dayjs(task.dueDate).isBefore(today) && dayjs(task.dueDate).isBefore(weekFromNow)
        ).length;
        const overdueCount = [...pendingRes.content, ...inProgressRes.content].filter((task) =>
          dayjs(task.dueDate).isBefore(today)
        ).length;

        const nextMetrics: Metric[] = [
          { label: "Tarefas pendentes", value: String(pendingRes.page.totalElements), meta: `${dueSoonCount} vencem esta semana` },
          { label: "Tarefas atrasadas", value: String(overdueCount), meta: "requer atenção" },
        ];

        if (enterprisesRes) {
          const enterpriseStatuses = enterprisesRes.data.content ?? [];
          const activeCount = enterpriseStatuses.filter(
            (e) => e.status === "planning" || e.status === "under_construction"
          ).length;
          const planningCount = enterpriseStatuses.filter((e) => e.status === "planning").length;
          nextMetrics.push({ label: "Projetos ativos", value: String(activeCount), meta: `${planningCount} em planeamento` });
        }

        if (admin) {
          const [teamRes, adminRes] = await Promise.all([
            api.get("/employees", { params: { page: 0, size: 1 } }),
            api.get("/employees", { params: { page: 0, size: 1, role: "ADMIN" } }),
          ]);
          // `/employees` serializa a página em `VIA_DTO` — `totalElements` vem
          // dentro de `page`, não no topo. Ler no topo dava "undefined".
          const teamTotal = normalizeSpringPage(teamRes.data).totalElements;
          const adminTotal = normalizeSpringPage(adminRes.data).totalElements;
          nextMetrics.push({
            label: "Membros da equipa",
            value: String(teamTotal),
            meta: `${adminTotal} administradores`,
          });
        }

        if (!cancelled) setMetrics(nextMetrics);
      } catch {
        if (!cancelled) setMetrics([]);
      }
    }

    load();
    return () => { cancelled = true; };
  }, [isAdmin, profileId]);

  return (
    <div>
      <h6 style={{ color: "var(--ind-accent-700)" }}>Acesso rápido</h6>
      <h1 style={{ margin: "0 0 20.4px" }}>
        {t("common.welcome", { defaultValue: "Bem-vindo" })}{user?.name ? `, ${user.name}` : ""}
      </h1>

      {/* O funcionário pica a partir daqui: o botão abre a câmara dentro da app e lê o
          QR da obra (ou, com alguma obra a aceitar a localização, oferece os dois métodos)
          — é a primeira coisa do ecrã, porque é o que ele faz todos os dias. */}
      {isEmployee() && (
        <Link to={clockPath} style={{ display: "block", marginBottom: "27.2px" }}>
          <Button type="primary" size="large" block icon={<QrcodeOutlined />} style={{ height: 72, fontSize: 22 }}>
            Picar ponto
          </Button>
        </Link>
      )}

      <div className="keep-cols" style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(160px, 1fr))", gap: "13.6px", marginBottom: "27.2px" }}>
        {metrics.map((m) => (
          <BlueprintCard key={m.label} style={{ padding: "13.6px" }}>
            <span className="ind-card-kicker">{m.label}</span>
            <div style={{ fontFamily: "var(--ind-font-heading)", fontSize: 34, lineHeight: 1 }}>{m.value}</div>
            <span className="ind-card-meta">{m.meta}</span>
          </BlueprintCard>
        ))}
      </div>

      {/* Quem paga (e quem aprova) vê logo o que está aprovado e por liquidar. */}
      {canManageWorks() && <ApprovedToPayCard />}

      <h6 style={{ color: "var(--ind-accent-700)" }}>Navegação</h6>
      <div className="keep-cols" style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit, minmax(220px, 1fr))", gap: "13.6px" }}>
        {canManageWorks() && (
          <Link to="/backoffice/empreendimentos" style={{ color: "inherit" }}>
            <BlueprintCard style={{ padding: "13.6px" }}>
              <BuildOutlined style={{ fontSize: 22, color: "var(--ind-color-accent)" }} />
              <span className="ind-card-title">Empreendimentos</span>
              <p className="ind-card-body">Consultar e gerir projetos em curso.</p>
            </BlueprintCard>
          </Link>
        )}
        {isEmployee() && (
          <Link to="/backoffice/ferias" style={{ color: "inherit" }}>
            <BlueprintCard style={{ padding: "13.6px" }}>
              <CalendarOutlined style={{ fontSize: 22, color: "var(--ind-color-accent)" }} />
              <span className="ind-card-title">As minhas férias</span>
              <p className="ind-card-body">Dias de férias, ausências e o calendário com os feriados.</p>
            </BlueprintCard>
          </Link>
        )}
        <Link to="/backoffice/tasks" style={{ color: "inherit" }}>
          <BlueprintCard style={{ padding: "13.6px" }}>
            <CheckSquareOutlined style={{ fontSize: 22, color: "var(--ind-color-accent)" }} />
            <span className="ind-card-title">{isAdmin() ? "Tarefas" : "Minhas Tarefas"}</span>
            <p className="ind-card-body">Consultar e gerir tarefas atribuídas.</p>
          </BlueprintCard>
        </Link>
        {isAdmin() && (
          <Link to="/team" style={{ color: "inherit" }}>
            <BlueprintCard style={{ padding: "13.6px" }}>
              <TeamOutlined style={{ fontSize: 22, color: "var(--ind-color-accent)" }} />
              <span className="ind-card-title">Equipa</span>
              <p className="ind-card-body">Picagens, férias, relatórios e contas.</p>
            </BlueprintCard>
          </Link>
        )}
      </div>
    </div>
  );
};
