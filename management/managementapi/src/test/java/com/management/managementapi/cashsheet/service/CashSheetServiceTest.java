package com.management.managementapi.cashsheet.service;

import com.management.managementapi.cashsheet.dto.CashSheetCreateRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetDetailDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLineRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetPatchRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetTopUpRequestDTO;
import com.management.managementapi.cashsheet.model.CashSheet;
import com.management.managementapi.cashsheet.model.CashSheetLine;
import com.management.managementapi.cashsheet.model.CashSheetStatus;
import com.management.managementapi.cashsheet.model.CashSheetTopUp;
import com.management.managementapi.cashsheet.repository.CashSheetLineRepository;
import com.management.managementapi.cashsheet.repository.CashSheetRepository;
import com.management.managementapi.cashsheet.repository.CashSheetTopUpRepository;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.model.ConstructionBudget;
import com.management.managementapi.enterprises.model.enums.PaymentMethod;
import com.management.managementapi.enterprises.repository.ConstructionBudgetRepository;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceRepository;
import com.management.managementapi.enterprises.service.PaymentService;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.model.Profile;
import com.management.managementapi.model.enums.ProfileRole;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.security.AuthContext;
import com.management.managementapi.service.attendance.AttendanceZone;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Folha de caixa, fase 2 (notes/roadmap/folha-de-caixa.md): numeração por gestor e ano, uma aberta
 * por gestor, transporte herdado do saldo gravado, saldo = transporte + entradas − despesas, folha
 * fechada recusa despesas/entradas, só a última se reabre, lote obrigatório em obra de vários lotes.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CashSheetServiceTest {

    @Mock private CashSheetRepository sheets;
    @Mock private CashSheetLineRepository lines;
    @Mock private CashSheetTopUpRepository topUps;
    @Mock private ProfileRepository profiles;
    @Mock private EnterpriseRepository enterprises;
    @Mock private ConstructionBudgetRepository budgets;
    @Mock private AuthContext authContext;
    @Mock private ConstructionInvoiceRepository invoices;
    @Mock private PaymentService payments;

    private static final UUID MANAGER_ID = UUID.randomUUID();
    private static final UUID ADMIN_ID = UUID.randomUUID();
    private static final UUID ENTERPRISE_ID = UUID.randomUUID();
    private final AttendanceZone zone = new AttendanceZone("Europe/Lisbon");
    private final int thisYear = zone.today().getYear();

    private CashSheetService service;

    @BeforeEach
    void setUp() {
        service = new CashSheetService(sheets, lines, topUps, profiles, enterprises, budgets, authContext, zone,
                invoices, payments);
        when(authContext.currentProfileId()).thenReturn(Optional.of(ADMIN_ID));
        when(profiles.findById(MANAGER_ID)).thenReturn(Optional.of(profile(MANAGER_ID, "Pedro Gomes", ProfileRole.SITE_MANAGER)));
        when(profiles.findAllById(any())).thenReturn(List.of(profile(MANAGER_ID, "Pedro Gomes", ProfileRole.SITE_MANAGER)));
        when(sheets.save(any(CashSheet.class))).thenAnswer(inv -> withId(inv.getArgument(0)));
        when(lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(any())).thenReturn(List.of());
        when(topUps.findBySheetIdOrderByReceivedOnAscCreatedAtAsc(any())).thenReturn(List.of());
        when(enterprises.existsById(ENTERPRISE_ID)).thenReturn(true);
    }

    // ── abrir ──────────────────────────────────────────────────

    @Test
    @DisplayName("a primeira folha do gestor é a nº 1 do ano, com transporte 0 e etiqueta PG <ano>/01")
    void firstSheet() {
        CashSheetDetailDTO created = service.open(new CashSheetCreateRequestDTO(MANAGER_ID));

        assertThat(created.summary().number()).isEqualTo(1);
        assertThat(created.summary().year()).isEqualTo(thisYear);
        assertThat(created.summary().openingBalance()).isEqualByComparingTo("0");
        assertThat(created.summary().label()).isEqualTo("PG " + thisYear + "/01");
        assertThat(created.summary().status()).isEqualTo(CashSheetStatus.OPEN);
    }

    @Test
    @DisplayName("a seguinte numera a partir da última do ano e herda o saldo gravado ao fechar")
    void nextSheetInheritsClosingBalance() {
        CashSheet previous = sheet(thisYear, 2, CashSheetStatus.CLOSED);
        previous.setClosingBalance(new BigDecimal("114.79"));
        when(sheets.findFirstByManagerIdAndYearOrderByNumberDesc(MANAGER_ID, thisYear)).thenReturn(Optional.of(previous));
        when(sheets.findFirstByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(Optional.of(previous));

        CashSheetDetailDTO created = service.open(new CashSheetCreateRequestDTO(MANAGER_ID));

        assertThat(created.summary().number()).isEqualTo(3);
        assertThat(created.summary().openingBalance()).isEqualByComparingTo("114.79");
    }

    @Test
    @DisplayName("no ano novo a numeração recomeça, mas o transporte vem da última folha do ano anterior")
    void newYearRestartsNumbering() {
        CashSheet lastYear = sheet(thisYear - 1, 9, CashSheetStatus.CLOSED);
        lastYear.setClosingBalance(new BigDecimal("40.00"));
        when(sheets.findFirstByManagerIdAndYearOrderByNumberDesc(MANAGER_ID, thisYear)).thenReturn(Optional.empty());
        when(sheets.findFirstByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(Optional.of(lastYear));

        CashSheetDetailDTO created = service.open(new CashSheetCreateRequestDTO(MANAGER_ID));

        assertThat(created.summary().number()).isEqualTo(1);
        assertThat(created.summary().openingBalance()).isEqualByComparingTo("40.00");
    }

    @Test
    @DisplayName("só uma folha aberta por gestor (CASH_001)")
    void oneOpenPerManager() {
        when(sheets.existsByManagerIdAndStatus(MANAGER_ID, CashSheetStatus.OPEN)).thenReturn(true);

        assertCode(() -> service.open(new CashSheetCreateRequestDTO(MANAGER_ID)), ErrorCode.CASH_SHEET_ALREADY_OPEN);
        verify(sheets, never()).save(any());
    }

    @Test
    @DisplayName("só um gestor de obra tem folha de caixa (CASH_005)")
    void onlySiteManagers() {
        UUID employeeId = UUID.randomUUID();
        when(profiles.findById(employeeId)).thenReturn(Optional.of(profile(employeeId, "Ana Silva", ProfileRole.EMPLOYEE)));

        assertCode(() -> service.open(new CashSheetCreateRequestDTO(employeeId)), ErrorCode.CASH_NOT_SITE_MANAGER);
    }

    // ── saldo ──────────────────────────────────────────────────

    @Test
    @DisplayName("saldo = transporte + entradas − despesas; fechar grava-o, a data e quem verificou")
    void closeStoresBalance() {
        CashSheet open = sheet(thisYear, 1, CashSheetStatus.OPEN);
        open.setOpeningBalance(new BigDecimal("250.00"));
        stubSheet(open);
        when(lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(open.getId())).thenReturn(List.of(
                line(open, "80.00"), line(open, "55.21"), line(open, "10.00")));
        when(topUps.findBySheetIdOrderByReceivedOnAscCreatedAtAsc(open.getId())).thenReturn(List.of(topUp(open, "100.00")));

        CashSheetDetailDTO closed = service.close(open.getId());

        assertThat(closed.summary().totalExpenses()).isEqualByComparingTo("145.21");
        assertThat(closed.summary().totalTopUps()).isEqualByComparingTo("100.00");
        assertThat(closed.summary().balance()).isEqualByComparingTo("204.79");
        assertThat(closed.closingBalance()).isEqualByComparingTo("204.79");
        assertThat(closed.summary().status()).isEqualTo(CashSheetStatus.CLOSED);
        assertThat(open.getClosedBy()).isEqualTo(ADMIN_ID);
        assertThat(open.getClosedAt()).isNotNull();
        assertThat(closed.summary().periodFrom()).isEqualTo(LocalDate.of(thisYear, 10, 16));
    }

    // ── folha fechada ──────────────────────────────────────────

    @Test
    @DisplayName("numa folha fechada não se lançam despesas nem entradas (CASH_003)")
    void closedSheetRefusesChanges() {
        CashSheet closed = sheet(thisYear, 1, CashSheetStatus.CLOSED);
        stubSheet(closed);

        assertCode(() -> service.addLine(closed.getId(), companyLine("10.00")), ErrorCode.CASH_SHEET_CLOSED);
        assertCode(() -> service.addTopUp(closed.getId(), new CashSheetTopUpRequestDTO(
                LocalDate.now(), PaymentMethod.NUMERARIO, new BigDecimal("50"), null, null, null)),
                ErrorCode.CASH_SHEET_CLOSED);
        verify(lines, never()).save(any());
        verify(topUps, never()).save(any());
    }

    // ── reabrir ────────────────────────────────────────────────

    @Test
    @DisplayName("reabrir a última folha apaga o saldo gravado")
    void reopenLast() {
        CashSheet closed = sheet(thisYear, 2, CashSheetStatus.CLOSED);
        closed.setClosingBalance(new BigDecimal("12.00"));
        stubSheet(closed);
        when(sheets.findFirstByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(Optional.of(closed));

        CashSheetDetailDTO reopened = service.reopen(closed.getId());

        assertThat(reopened.summary().status()).isEqualTo(CashSheetStatus.OPEN);
        assertThat(closed.getClosingBalance()).isNull();
        assertThat(closed.getClosedBy()).isNull();
    }

    @Test
    @DisplayName("reabrir uma folha que não é a última recusa (CASH_010)")
    void reopenNotLast() {
        CashSheet older = sheet(thisYear, 1, CashSheetStatus.CLOSED);
        CashSheet newer = sheet(thisYear, 2, CashSheetStatus.OPEN);
        stubSheet(older);
        when(sheets.findFirstByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(Optional.of(newer));

        assertCode(() -> service.reopen(older.getId()), ErrorCode.CASH_SHEET_REOPEN_NOT_LAST);
    }

    // ── transporte ─────────────────────────────────────────────

    @Test
    @DisplayName("o transporte só se edita na primeira folha do gestor (CASH_014)")
    void openingBalanceOnlyOnFirst() {
        CashSheet first = sheet(thisYear, 1, CashSheetStatus.CLOSED);
        CashSheet second = sheet(thisYear, 2, CashSheetStatus.OPEN);
        stubSheet(second);
        when(sheets.findByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(List.of(second, first));

        assertCode(() -> service.patch(second.getId(), new CashSheetPatchRequestDTO(new BigDecimal("300"), null)),
                ErrorCode.CASH_OPENING_BALANCE_LOCKED);

        CashSheet only = sheet(thisYear, 1, CashSheetStatus.OPEN);
        stubSheet(only);
        when(sheets.findByManagerIdOrderByYearDescNumberDesc(MANAGER_ID)).thenReturn(List.of(only));
        service.patch(only.getId(), new CashSheetPatchRequestDTO(new BigDecimal("250.00"), null));
        assertThat(only.getOpeningBalance()).isEqualByComparingTo("250.00");
    }

    // ── obra e lote ────────────────────────────────────────────

    @Test
    @DisplayName("obra com vários lotes: sem lote recusa (CASH_013); com um lote só, a app escolhe-o")
    void lotRules() {
        CashSheet open = sheet(thisYear, 1, CashSheetStatus.OPEN);
        stubSheet(open);
        ConstructionBudget lotA = lot("Lote A");
        ConstructionBudget lotB = lot("Lote B");
        when(budgets.findByEnterpriseIdOrderBySortOrderAscCreatedAtAsc(ENTERPRISE_ID)).thenReturn(List.of(lotA, lotB));

        assertCode(() -> service.addLine(open.getId(), projectLine(null)), ErrorCode.CASH_BUDGET_REQUIRED);

        when(budgets.findByEnterpriseIdOrderBySortOrderAscCreatedAtAsc(ENTERPRISE_ID)).thenReturn(List.of(lotA));
        service.addLine(open.getId(), projectLine(null));
        ArgumentCaptor<CashSheetLine> saved = ArgumentCaptor.forClass(CashSheetLine.class);
        verify(lines).save(saved.capture());
        assertThat(saved.getValue().getBudgetId()).isEqualTo(lotA.getId());
    }

    @Test
    @DisplayName("um lote apagado (soft-delete) não conta nem se pode escolher")
    void deletedLotDoesNotCount() {
        CashSheet open = sheet(thisYear, 1, CashSheetStatus.OPEN);
        stubSheet(open);
        ConstructionBudget live = lot("Lote A");
        ConstructionBudget deleted = lot("Lote B");
        deleted.setDeletedAt(OffsetDateTime.now());
        when(budgets.findByEnterpriseIdOrderBySortOrderAscCreatedAtAsc(ENTERPRISE_ID)).thenReturn(List.of(live, deleted));

        assertCode(() -> service.addLine(open.getId(), projectLine(deleted.getId())), ErrorCode.BUDGET_LOT_NOT_FOUND);
        service.addLine(open.getId(), projectLine(null));
    }

    @Test
    @DisplayName("despesa da empresa: sem obra nem lote")
    void companyExpense() {
        CashSheet open = sheet(thisYear, 1, CashSheetStatus.OPEN);
        stubSheet(open);

        service.addLine(open.getId(), companyLine("10.00"));

        ArgumentCaptor<CashSheetLine> saved = ArgumentCaptor.forClass(CashSheetLine.class);
        verify(lines).save(saved.capture());
        assertThat(saved.getValue().getEnterpriseId()).isNull();
        assertThat(saved.getValue().getBudgetId()).isNull();
        assertThat(saved.getValue().getRegisteredBy()).isEqualTo(ADMIN_ID);
    }

    @Test
    @DisplayName("etiqueta: iniciais do 1.º e do último nome")
    void labels() {
        assertThat(CashSheetService.label("Pedro Miguel Gomes", 2026, 3)).isEqualTo("PG 2026/03");
        assertThat(CashSheetService.label("Carlos", 2026, 12)).isEqualTo("C 2026/12");
        assertThat(CashSheetService.label(null, 2026, 1)).isEqualTo("? 2026/01");
    }

    // ── fixtures ───────────────────────────────────────────────

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(code);
    }

    private void stubSheet(CashSheet sheet) {
        when(sheets.findById(sheet.getId())).thenReturn(Optional.of(sheet));
    }

    private static CashSheet withId(CashSheet sheet) {
        if (sheet.getId() == null) sheet.setId(UUID.randomUUID());
        return sheet;
    }

    private static CashSheet sheet(int year, int number, CashSheetStatus status) {
        CashSheet sheet = new CashSheet();
        sheet.setId(UUID.randomUUID());
        sheet.setManagerId(MANAGER_ID);
        sheet.setYear(year);
        sheet.setNumber(number);
        sheet.setStatus(status);
        return sheet;
    }

    private CashSheetLine line(CashSheet sheet, String amount) {
        CashSheetLine line = new CashSheetLine();
        line.setId(UUID.randomUUID());
        line.setSheetId(sheet.getId());
        line.setSpentOn(LocalDate.of(thisYear, 10, 16));
        line.setDescription("despesa");
        line.setAmount(new BigDecimal(amount));
        return line;
    }

    private static CashSheetTopUp topUp(CashSheet sheet, String amount) {
        CashSheetTopUp topUp = new CashSheetTopUp();
        topUp.setId(UUID.randomUUID());
        topUp.setSheetId(sheet.getId());
        topUp.setReceivedOn(LocalDate.now());
        topUp.setMethod(PaymentMethod.TRANSFERENCIA);
        topUp.setAmount(new BigDecimal(amount));
        return topUp;
    }

    private static ConstructionBudget lot(String name) {
        ConstructionBudget lot = new ConstructionBudget();
        lot.setId(UUID.randomUUID());
        lot.setName(name);
        return lot;
    }

    private static CashSheetLineRequestDTO companyLine(String amount) {
        return new CashSheetLineRequestDTO(LocalDate.now(), "Software Vilatro", null, null, new BigDecimal(amount), null);
    }

    private static CashSheetLineRequestDTO projectLine(UUID budgetId) {
        return new CashSheetLineRequestDTO(LocalDate.now(), "Presença PSP", ENTERPRISE_ID, budgetId, new BigDecimal("55.21"), null);
    }

    private static Profile profile(UUID id, String name, ProfileRole role) {
        Profile profile = new Profile();
        profile.setId(id);
        profile.setName(name);
        profile.setRole(role);
        return profile;
    }
}
