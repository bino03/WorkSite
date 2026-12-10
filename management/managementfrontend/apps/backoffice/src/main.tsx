import './i18n';
import ReactDOM from "react-dom/client";
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";
import { ConfigProvider } from "antd";
import { AuthProvider } from "./context/AuthContext";
import { ConfirmDialogProvider } from "./context/ConfirmDialogContext";
import { ErrorBoundary } from "./components/common/ErrorBoundary";
import { antdTheme } from "./theme";
import { Login } from "./pages/Login";
import { LoginLoadingPage } from "./pages/LoginLoadingPage";
import { ForgotPassword } from "./pages/ForgotPassword";
import { ResetPassword } from "./pages/ResetPassword";
import { NotFoundPage } from "./pages/NotFoundPage";
import AppLayout from "./layouts/AppLayout";
import TeamLayout from "./layouts/TeamLayout";
import LegacyEmployeeRedirect from "./layouts/shell/LegacyEmployeeRedirect";
import TeamTodayPage from "./pages/team/TeamTodayPage";
import TimeEntriesPage from "./pages/team/TimeEntriesPage";
import AbsencesPage from "./pages/team/AbsencesPage";
import ReportsPage from "./pages/team/ReportsPage";
import WorkSchedulesPage from "./pages/team/settings/WorkSchedulesPage";
import HolidaysPage from "./pages/team/settings/HolidaysPage";
import { BackofficeHome } from "./pages/backoffice/BackofficeHome";
import { PrivateRoute } from "./PrivateRoute";
import EmployeesList from "./pages/backoffice/EmployeesList";
import EmployeeProfilePage from "./pages/backoffice/employee/EmployeeProfilePage";
import EnterprisesList from "./pages/enterprises/EnterprisesList";
import ConstructionBudgetPage from "./pages/backoffice/enterprise/ConstructionBudgetPage";
import EnterpriseInvoicesPage from "./pages/backoffice/enterprise/EnterpriseInvoicesPage";
import ClassifyInvoicesPage from "./pages/backoffice/enterprise/ClassifyInvoicesPage";
import UnidentifiedInvoicesPage from "./pages/backoffice/invoices/UnidentifiedInvoicesPage";
import CompanyInvoicesPage from "./pages/backoffice/invoices/CompanyInvoicesPage";
import OutstandingInvoicesPage from "./pages/backoffice/invoices/OutstandingInvoicesPage";
import InvoiceIncidentsPage from "./pages/backoffice/invoices/InvoiceIncidentsPage";
import CashSheetsPage from "./pages/backoffice/cashSheets/CashSheetsPage";
import CashSheetPage from "./pages/backoffice/cashSheets/CashSheetPage";
import CashSheetPrintPage from "./pages/backoffice/cashSheets/CashSheetPrintPage";
import TasksPage from "./pages/backoffice/TasksPage";
import AcceptInvitePage from "./pages/AcceptInvitePage";
import ClockPage from "./pages/clock/ClockPage";
import MyVacationsPage from "./pages/me/MyVacationsPage";
import "antd/dist/reset.css";
import "./index.css";
import "./colors.css";

const App = () => (
  <BrowserRouter>
    <ConfigProvider theme={antdTheme}>
      <ErrorBoundary>
        <AuthProvider>
        <ConfirmDialogProvider>
          <Routes>
            <Route path="/" element={<Navigate to="/login" replace />} />
            <Route path="/login" element={<Login />} />
            <Route path="/loading" element={<LoginLoadingPage />} />
            <Route path="/forgot-password" element={<ForgotPassword />} />
            <Route path="/reset-password" element={<ResetPassword />} />

            {/* Rota pública de aceitação de convite */}
            <Route path="/accept-invite" element={<AcceptInvitePage />} />

            {/* Picar ponto pelo QR da obra — fora do AppLayout, para o telemóvel. A própria
                página trata da sessão (recupera-a dos cookies ou vai ao login e volta). */}
            <Route path="/picar" element={<ClockPage />} />

            {/* A folha de caixa para imprimir — fora do shell (só a folha, A4), mas com sessão. */}
            <Route path="/print/cash-sheets/:id" element={<PrivateRoute><CashSheetPrintPage /></PrivateRoute>} />

            {/* Rotas protegidas do backoffice */}
            <Route path="/backoffice/*" element={<PrivateRoute><AppLayout /></PrivateRoute>}>
              <Route index element={<BackofficeHome />} />
              {/* A gestão de contas mudou-se para o espaço Equipa a 2026-10-07; os links
                  antigos continuam a funcionar. */}
              <Route path="funcionarios" element={<Navigate to="/team/employees" replace />} />
              <Route path="funcionarios/:id" element={<LegacyEmployeeRedirect />} />
              <Route path="empreendimentos" element={<EnterprisesList />} />
              <Route path="empreendimentos/:enterpriseId/budget" element={<ConstructionBudgetPage />} />
              <Route path="empreendimentos/:enterpriseId/invoices" element={<EnterpriseInvoicesPage />} />
              <Route path="empreendimentos/:enterpriseId/classify" element={<ClassifyInvoicesPage />} />
              <Route path="invoices/unidentified" element={<UnidentifiedInvoicesPage />} />
              <Route path="invoices/outstanding" element={<OutstandingInvoicesPage />} />
              <Route path="invoices/company" element={<CompanyInvoicesPage />} />
              <Route path="invoices/incidents" element={<InvoiceIncidentsPage />} />
              <Route path="cash-sheets" element={<CashSheetsPage />} />
              <Route path="cash-sheets/:id" element={<CashSheetPage />} />
              <Route path="tasks" element={<TasksPage />} />
              <Route path="ferias" element={<MyVacationsPage />} />
            </Route>

            {/* Espaço Equipa — só ADMIN (o TeamLayout devolve um EMPLOYEE a Obras) */}
            <Route path="/team/*" element={<PrivateRoute><TeamLayout /></PrivateRoute>}>
              <Route index element={<TeamTodayPage />} />
              <Route path="time-entries" element={<TimeEntriesPage />} />
              <Route path="absences" element={<AbsencesPage />} />
              <Route path="reports" element={<ReportsPage />} />
              <Route path="employees" element={<EmployeesList />} />
              <Route path="employees/:id" element={<EmployeeProfilePage />} />
              <Route path="settings/schedules" element={<WorkSchedulesPage />} />
              <Route path="settings/holidays" element={<HolidaysPage />} />
            </Route>

            {/* 404 */}
            <Route path="*" element={<NotFoundPage />} />
          </Routes>
        </ConfirmDialogProvider>
        </AuthProvider>
      </ErrorBoundary>
    </ConfigProvider>
  </BrowserRouter>
);

ReactDOM.createRoot(document.getElementById("root")!).render(<App />);
