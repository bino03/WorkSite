package com.management.managementapi.cashsheet.service;

import com.management.managementapi.cashsheet.dto.CashSheetDetailDTO;
import com.management.managementapi.cashsheet.dto.CashSheetInvoiceCandidateDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLineRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLinkInvoiceRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetRecentInvoiceDTO;
import com.management.managementapi.cashsheet.model.CashSheet;
import com.management.managementapi.cashsheet.model.CashSheetLine;
import com.management.managementapi.cashsheet.model.CashSheetStatus;
import com.management.managementapi.cashsheet.repository.CashSheetLineRepository;
import com.management.managementapi.cashsheet.repository.CashSheetRepository;
import com.management.managementapi.cashsheet.repository.CashSheetTopUpRepository;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.model.ConstructionBudget;
import com.management.managementapi.enterprises.model.ConstructionInvoice;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.model.Payment;
import com.management.managementapi.enterprises.repository.ConstructionBudgetRepository;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceRepository;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.enterprises.repository.InvoicePaymentRepository;
import com.management.managementapi.enterprises.repository.PaymentRepository;
import com.management.managementapi.enterprises.service.PaymentService;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.model.Profile;
import com.management.managementapi.model.enums.ProfileRole;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.security.AuthContext;
import com.management.managementapi.integrations.supabase.SignedUrlService;
import com.management.managementapi.integrations.supabase.SupabaseStorageService;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Fase 3 da folha de caixa: associar uma fatura a uma despesa paga-a (notes/roadmap/folha-de-caixa.md).
 * O {@link PaymentService} é mock — aqui prova-se o que a folha lhe pede; a guarda do lado dos
 * pagamentos (CASH_011) prova-se com um {@link PaymentService} real no fim.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CashSheetInvoiceLinkTest {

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
    private static final UUID ENTERPRISE_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private final AttendanceZone zone = new AttendanceZone("Europe/Lisbon");
    private final int year = zone.today().getYear();

    private CashSheetService service;
    private CashSheet sheet;
    private CashSheetLine line;
    private ConstructionInvoice invoice;

    @BeforeEach
    void setUp() {
        service = new CashSheetService(sheets, lines, topUps, profiles, enterprises, budgets, authContext, zone,
                invoices, payments);
        Profile manager = new Profile();
        manager.setId(MANAGER_ID);
        manager.setName("Pedro Gomes");
        manager.setRole(ProfileRole.SITE_MANAGER);
        when(profiles.findAllById(any())).thenReturn(List.of(manager));
        when(lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(any())).thenReturn(List.of());
        when(topUps.findBySheetIdOrderByReceivedOnAscCreatedAtAsc(any())).thenReturn(List.of());

        sheet = new CashSheet();
        sheet.setId(UUID.randomUUID());
        sheet.setManagerId(MANAGER_ID);
        sheet.setYear(year);
        sheet.setNumber(3);
        sheet.setOpeningBalance(BigDecimal.ZERO);
        sheet.setStatus(CashSheetStatus.OPEN);
        when(sheets.findById(sheet.getId())).thenReturn(Optional.of(sheet));

        line = new CashSheetLine();
        line.setId(UUID.randomUUID());
        line.setSheetId(sheet.getId());
        line.setSpentOn(LocalDate.of(year, 10, 16));
        line.setDescription("Presença PSP");
        line.setEnterpriseId(ENTERPRISE_ID);
        line.setAmount(new BigDecimal("55.21"));
        when(lines.findById(line.getId())).thenReturn(Optional.of(line));

        invoice = invoice("FT 2026/1", "55.21", ENTERPRISE_ID);
        when(invoices.findById(invoice.getId())).thenReturn(Optional.of(invoice));
        when(lines.findByInvoiceId(invoice.getId())).thenReturn(Optional.empty());
        when(payments.paidAmount(invoice.getId())).thenReturn(BigDecimal.ZERO);
        when(payments.netAmount(invoice)).thenReturn(new BigDecimal("55.21"));

        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        when(payments.registerAllocated(anyMap(), any(), any(), any(), any())).thenReturn(payment);
    }

    // ── associar ───────────────────────────────────────────────

    @Test
    @DisplayName("associar paga a fatura: numerário, na data da despesa, com a folha na referência e o gestor nas notas")
    @SuppressWarnings("unchecked")
    void linkPaysTheInvoice() {
        service.linkInvoice(sheet.getId(), line.getId(), new CashSheetLinkInvoiceRequestDTO(invoice.getId()));

        ArgumentCaptor<Map<ConstructionInvoice, BigDecimal>> allocations = ArgumentCaptor.forClass(Map.class);
        verify(payments).registerAllocated(allocations.capture(), eq(LocalDate.of(year, 10, 16)), eq("NUMERARIO"),
                eq("Folha de caixa PG " + year + "/03"), eq("Pago por Pedro Gomes"));
        assertThat(allocations.getValue()).containsOnlyKeys(invoice);
        assertThat(allocations.getValue().get(invoice)).isEqualByComparingTo("55.21");
        assertThat(line.getInvoiceId()).isEqualTo(invoice.getId());
        assertThat(line.getPaymentId()).isEqualTo(PAYMENT_ID);
        verify(lines).save(line);
    }

    @Test
    @DisplayName("funciona com a folha fechada — a fatura chega depois de a folha ser verificada")
    void linkWorksOnClosedSheet() {
        sheet.setStatus(CashSheetStatus.CLOSED);

        service.linkInvoice(sheet.getId(), line.getId(), new CashSheetLinkInvoiceRequestDTO(invoice.getId()));

        assertThat(line.getPaymentId()).isEqualTo(PAYMENT_ID);
    }

    @Test
    @DisplayName("líquido diferente do valor da despesa → CASH_006, sem pagamento")
    void amountMismatch() {
        when(payments.netAmount(invoice)).thenReturn(new BigDecimal("55.20"));

        assertCode(() -> service.linkInvoice(sheet.getId(), line.getId(),
                new CashSheetLinkInvoiceRequestDTO(invoice.getId())), ErrorCode.CASH_INVOICE_AMOUNT_MISMATCH);
        verify(payments, never()).registerAllocated(anyMap(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("fatura já com pagamentos → CASH_007")
    void invoiceWithPayments() {
        when(payments.paidAmount(invoice.getId())).thenReturn(new BigDecimal("10.00"));

        assertCode(() -> service.linkInvoice(sheet.getId(), line.getId(),
                new CashSheetLinkInvoiceRequestDTO(invoice.getId())), ErrorCode.CASH_INVOICE_HAS_PAYMENTS);
    }

    @Test
    @DisplayName("fatura já associada a outra despesa → CASH_009")
    void invoiceLinkedElsewhere() {
        CashSheetLine other = new CashSheetLine();
        other.setId(UUID.randomUUID());
        when(lines.findByInvoiceId(invoice.getId())).thenReturn(Optional.of(other));

        assertCode(() -> service.linkInvoice(sheet.getId(), line.getId(),
                new CashSheetLinkInvoiceRequestDTO(invoice.getId())), ErrorCode.CASH_INVOICE_ALREADY_LINKED);
    }

    @Test
    @DisplayName("a despesa já tem fatura → CASH_009 (desassocia-se primeiro)")
    void lineAlreadyHasInvoice() {
        line.setInvoiceId(UUID.randomUUID());

        assertCode(() -> service.linkInvoice(sheet.getId(), line.getId(),
                new CashSheetLinkInvoiceRequestDTO(invoice.getId())), ErrorCode.CASH_INVOICE_ALREADY_LINKED);
    }

    // ── desassociar, apagar, editar ────────────────────────────

    @Test
    @DisplayName("desassociar apaga o pagamento (a fatura volta a por pagar) e limpa a linha, mesmo com a folha fechada")
    void unlinkDeletesPayment() {
        sheet.setStatus(CashSheetStatus.CLOSED);
        line.setInvoiceId(invoice.getId());
        line.setPaymentId(PAYMENT_ID);

        service.unlinkInvoice(sheet.getId(), line.getId());

        verify(payments).deleteForCashSheet(PAYMENT_ID);
        assertThat(line.getInvoiceId()).isNull();
        assertThat(line.getPaymentId()).isNull();
    }

    @Test
    @DisplayName("apagar uma despesa com fatura apaga também o pagamento")
    void deleteLineDeletesPayment() {
        line.setInvoiceId(invoice.getId());
        line.setPaymentId(PAYMENT_ID);

        service.deleteLine(sheet.getId(), line.getId());

        verify(lines).delete(line);
        verify(payments).deleteForCashSheet(PAYMENT_ID);
    }

    @Test
    @DisplayName("mudar o valor de uma despesa com fatura → CASH_006; a descrição muda-se à vontade")
    void editLinkedLineAmount() {
        line.setInvoiceId(invoice.getId());
        line.setPaymentId(PAYMENT_ID);
        when(enterprises.existsById(ENTERPRISE_ID)).thenReturn(true);

        assertCode(() -> service.updateLine(sheet.getId(), line.getId(), new CashSheetLineRequestDTO(
                line.getSpentOn(), "Presença PSP", null, null, new BigDecimal("60.00"), null)),
                ErrorCode.CASH_INVOICE_AMOUNT_MISMATCH);

        service.updateLine(sheet.getId(), line.getId(), new CashSheetLineRequestDTO(
                line.getSpentOn(), "Presença PSP (2h)", null, null, new BigDecimal("55.21"), null));
        assertThat(line.getDescription()).isEqualTo("Presença PSP (2h)");
    }

    // ── candidatas ─────────────────────────────────────────────

    @Test
    @DisplayName("candidatas: só líquido igual ao valor, sem NC, e as da obra da despesa primeiro")
    void candidates() {
        ConstructionInvoice otherProject = invoice("FT A", "55.21", UUID.randomUUID());
        ConstructionInvoice noProject = invoice("FT B", "55.21", null);
        ConstructionInvoice sameProject = invoice("FT C", "55.21", ENTERPRISE_ID);
        ConstructionInvoice creditedDown = invoice("FT D", "80.00", ENTERPRISE_ID); // líquido 55.21 por uma NC
        ConstructionInvoice tooBig = invoice("FT E", "60.00", ENTERPRISE_ID);
        ConstructionInvoice creditNote = invoice("NC F", "55.21", ENTERPRISE_ID);
        creditNote.setDocumentType(ConstructionInvoice.DocumentType.CREDIT_NOTE);
        List<ConstructionInvoice> found = List.of(otherProject, noProject, sameProject, creditedDown, tooBig, creditNote);
        when(invoices.findCashSheetCandidates(any())).thenReturn(found);
        when(payments.netAmounts(any())).thenReturn(Map.of(
                otherProject.getId(), new BigDecimal("55.21"),
                noProject.getId(), new BigDecimal("55.210"),
                sameProject.getId(), new BigDecimal("55.21"),
                creditedDown.getId(), new BigDecimal("55.21"),
                tooBig.getId(), new BigDecimal("60.00")));

        List<CashSheetInvoiceCandidateDTO> candidates = service.invoiceCandidates(sheet.getId(), line.getId());

        assertThat(candidates).extracting(CashSheetInvoiceCandidateDTO::invoiceNumber)
                .containsExactly("FT C", "FT D", "FT A", "FT B");
        assertThat(candidates.get(0).sameEnterprise()).isTrue();
        assertThat(candidates.get(3).enterpriseName()).isNull();
    }

    @Test
    @DisplayName("a linha com fatura mostra o nº e a obra da fatura, não a escrita pelo gestor")
    void lineShowsInvoiceProject() {
        Enterprise invoiceProject = enterprise(UUID.randomUUID(), "Moradia T3");
        invoice.setEnterprise(invoiceProject);
        line.setInvoiceId(invoice.getId());
        line.setPaymentId(PAYMENT_ID);
        when(lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(sheet.getId())).thenReturn(List.of(line));
        when(invoices.findAllById(any())).thenReturn(List.of(invoice));
        when(enterprises.findAllById(any())).thenReturn(List.of(
                enterprise(ENTERPRISE_ID, "Edifício Sol"), invoiceProject));
        when(budgets.findByEnterpriseIdInAndDeletedAtIsNullOrderBySortOrderAsc(any())).thenReturn(List.of());
        when(budgets.findAllById(any())).thenReturn(List.of());

        CashSheetDetailDTO detail = service.get(sheet.getId());

        assertThat(detail.lines()).singleElement().satisfies(dto -> {
            assertThat(dto.enterpriseName()).isEqualTo("Edifício Sol");
            assertThat(dto.invoiceNumber()).isEqualTo("FT 2026/1");
            assertThat(dto.invoiceEnterpriseName()).isEqualTo("Moradia T3");
            assertThat(dto.paymentId()).isEqualTo(PAYMENT_ID);
        });
    }

    // ── lançar já com a fatura ─────────────────────────────────

    @Test
    @DisplayName("lançar uma despesa com fatura associa-a e paga-a logo")
    void addLineWithInvoice() {
        when(enterprises.existsById(ENTERPRISE_ID)).thenReturn(true);

        service.addLine(sheet.getId(), newLine("55.21"));

        verify(payments).registerAllocated(anyMap(), eq(LocalDate.of(year, 10, 16)), eq("NUMERARIO"),
                eq("Folha de caixa PG " + year + "/03"), eq("Pago por Pedro Gomes"));
        ArgumentCaptor<CashSheetLine> saved = ArgumentCaptor.forClass(CashSheetLine.class);
        verify(lines, atLeastOnce()).save(saved.capture());
        assertThat(saved.getValue().getInvoiceId()).isEqualTo(invoice.getId());
        assertThat(saved.getValue().getPaymentId()).isEqualTo(PAYMENT_ID);
    }

    @Test
    @DisplayName("lançar com fatura de outro valor → CASH_006; numa folha fechada → não se lança")
    void addLineWithInvoiceRefused() {
        when(enterprises.existsById(ENTERPRISE_ID)).thenReturn(true);
        assertCode(() -> service.addLine(sheet.getId(), newLine("60.00")), ErrorCode.CASH_INVOICE_AMOUNT_MISMATCH);

        sheet.setStatus(CashSheetStatus.CLOSED);
        assertCode(() -> service.addLine(sheet.getId(), newLine("55.21")), ErrorCode.CASH_SHEET_CLOSED);
        verify(payments, never()).registerAllocated(anyMap(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("últimas faturas: pela ordem da query, sem NC nem anuladas, com obra e lote (só se vivo)")
    void recentInvoices() {
        ConstructionBudget live = lot("Lote 1");
        ConstructionBudget deleted = lot("Lote 2");
        deleted.setDeletedAt(OffsetDateTime.now());
        ConstructionInvoice withLot = invoice("FT A", "10.00", ENTERPRISE_ID);
        withLot.setBudget(live);
        ConstructionInvoice withDeletedLot = invoice("FT B", "20.00", ENTERPRISE_ID);
        withDeletedLot.setBudget(deleted);
        ConstructionInvoice voided = invoice("FT C", "30.00", ENTERPRISE_ID);
        ConstructionInvoice creditNote = invoice("NC D", "40.00", ENTERPRISE_ID);
        creditNote.setDocumentType(ConstructionInvoice.DocumentType.CREDIT_NOTE);
        when(invoices.findRecentForCashSheet(any())).thenReturn(List.of(withLot, withDeletedLot, voided, creditNote));
        when(payments.netAmounts(any())).thenReturn(Map.of(
                withLot.getId(), new BigDecimal("8.00"),
                withDeletedLot.getId(), new BigDecimal("20.00"),
                voided.getId(), BigDecimal.ZERO));

        List<CashSheetRecentInvoiceDTO> recent = service.recentInvoices();

        assertThat(recent).extracting(CashSheetRecentInvoiceDTO::invoiceNumber).containsExactly("FT A", "FT B");
        assertThat(recent.get(0).netAmount()).isEqualByComparingTo("8.00");
        assertThat(recent.get(0).enterpriseId()).isEqualTo(ENTERPRISE_ID);
        assertThat(recent.get(0).budgetId()).isEqualTo(live.getId());
        assertThat(recent.get(1).budgetId()).isNull();
    }

    @Test
    @DisplayName("fatura por identificar: a linha mostra a obra escrita na despesa; da empresa, não")
    void unidentifiedInvoiceFallsBackToLineProject() {
        invoice.setEnterprise(null);
        invoice.setScope(ConstructionInvoice.Scope.UNIDENTIFIED);
        line.setInvoiceId(invoice.getId());
        when(lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(sheet.getId())).thenReturn(List.of(line));
        when(invoices.findAllById(any())).thenReturn(List.of(invoice));
        when(enterprises.findAllById(any())).thenReturn(List.of(enterprise(ENTERPRISE_ID, "Edifício Sol")));
        when(budgets.findByEnterpriseIdInAndDeletedAtIsNullOrderBySortOrderAsc(any())).thenReturn(List.of());

        assertThat(service.get(sheet.getId()).lines().get(0).invoiceEnterpriseName()).isEqualTo("Edifício Sol");

        invoice.setScope(ConstructionInvoice.Scope.COMPANY);
        assertThat(service.get(sheet.getId()).lines().get(0).invoiceEnterpriseName()).isNull();
    }

    // ── o lado dos pagamentos ──────────────────────────────────

    @Test
    @DisplayName("anular pelo ecrã das faturas um pagamento da folha → CASH_011, e nada se apaga")
    void paymentDeleteRefusesCashSheetPayment() {
        PaymentRepository paymentRepository = mock(PaymentRepository.class);
        InvoicePaymentRepository invoicePaymentRepository = mock(InvoicePaymentRepository.class);
        CashSheetLineRepository cashLines = mock(CashSheetLineRepository.class);
        when(cashLines.findByPaymentId(PAYMENT_ID)).thenReturn(Optional.of(line));
        PaymentService real = new PaymentService(paymentRepository, invoicePaymentRepository, invoices, profiles,
                mock(SupabaseStorageService.class), mock(SignedUrlService.class), authContext, cashLines);

        assertCode(() -> real.delete(PAYMENT_ID), ErrorCode.CASH_PAYMENT_FROM_SHEET);
        verify(paymentRepository, never()).delete(any());
    }

    // ── auxiliares ─────────────────────────────────────────────

    private CashSheetLineRequestDTO newLine(String amount) {
        return new CashSheetLineRequestDTO(LocalDate.of(year, 10, 16), "Presença PSP", ENTERPRISE_ID, null,
                new BigDecimal(amount), invoice.getId());
    }

    private static ConstructionBudget lot(String name) {
        ConstructionBudget lot = new ConstructionBudget();
        lot.setId(UUID.randomUUID());
        lot.setName(name);
        return lot;
    }

    private ConstructionInvoice invoice(String number, String total, UUID enterpriseId) {
        ConstructionInvoice inv = new ConstructionInvoice();
        inv.setId(UUID.randomUUID());
        inv.setInvoiceNumber(number);
        inv.setTotalAmount(new BigDecimal(total));
        if (enterpriseId != null) {
            inv.setEnterprise(enterprise(enterpriseId, "Obra " + number));
        }
        return inv;
    }

    private static Enterprise enterprise(UUID id, String name) {
        Enterprise enterprise = new Enterprise();
        enterprise.setId(id);
        enterprise.setName(name);
        return enterprise;
    }

    private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode code) {
        assertThatThrownBy(call)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(code);
    }
}
