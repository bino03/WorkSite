package com.management.managementapi.enterprises.service;

import com.management.managementapi.cashsheet.repository.CashSheetLineRepository;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.dto.payment.AggregatePaymentRequestDTO;
import com.management.managementapi.enterprises.dto.payment.AggregatePaymentResultDTO;
import com.management.managementapi.enterprises.dto.payment.MarkPaidRequestDTO;
import com.management.managementapi.enterprises.dto.payment.PaymentResponseDTO;
import com.management.managementapi.enterprises.model.ConstructionInvoice;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.model.InvoicePayment;
import com.management.managementapi.enterprises.model.Payment;
import com.management.managementapi.enterprises.model.enums.PaymentMethod;
import com.management.managementapi.enterprises.model.enums.PaymentStatus;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceRepository;
import com.management.managementapi.enterprises.repository.InvoicePaymentRepository;
import com.management.managementapi.enterprises.repository.PaymentRepository;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.exeption.FileUploadException;
import com.management.managementapi.integrations.supabase.SignedUrlService;
import com.management.managementapi.integrations.supabase.SupabaseStorageService;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.security.AuthContext;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * As invariantes da fase 2 que são fáceis de partir sem dar por isso:
 *
 * <ol>
 *   <li>marcar sem valor paga o líquido e a fatura fica {@code PAID};</li>
 *   <li>um valor abaixo do líquido deixa-a {@code PARTIAL} — a única via de parcial nesta fase;</li>
 *   <li>um agregado só junta faturas da mesma obra;</li>
 *   <li>um agregado cujo movimento não chega para a soma não grava nada e diz quais ficam de fora;</li>
 *   <li>anular apaga o pagamento e as ligações — a fatura volta a {@code UNPAID} por derivação.</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock private PaymentRepository paymentRepository;
    @Mock private InvoicePaymentRepository invoicePaymentRepository;
    @Mock private ConstructionInvoiceRepository invoiceRepository;
    @Mock private ProfileRepository profileRepository;
    @Mock private SupabaseStorageService storageService;
    @Mock private SignedUrlService signedUrls;
    @Mock private AuthContext authContext;
    @Mock private CashSheetLineRepository cashSheetLineRepository;

    private static final UUID INVOICE_ID = UUID.randomUUID();
    private static final UUID PAYMENT_ID = UUID.randomUUID();
    private static final UUID PROFILE_ID = UUID.randomUUID();
    private static final UUID ENTERPRISE_A = UUID.randomUUID();
    private static final UUID ENTERPRISE_B = UUID.randomUUID();

    private PaymentService service() {
        when(authContext.currentProfileId()).thenReturn(Optional.of(PROFILE_ID));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(call -> {
            Payment p = call.getArgument(0);
            if (p.getId() == null) {
                p.setId(PAYMENT_ID);
            }
            return p;
        });
        when(invoicePaymentRepository.save(any(InvoicePayment.class))).thenAnswer(call -> call.getArgument(0));
        return new PaymentService(paymentRepository, invoicePaymentRepository, invoiceRepository,
                profileRepository, storageService, signedUrls, authContext, cashSheetLineRepository);
    }

    private ConstructionInvoice invoice(UUID id, UUID enterpriseId, BigDecimal total) {
        ConstructionInvoice inv = new ConstructionInvoice();
        inv.setId(id);
        inv.setScope(ConstructionInvoice.Scope.PROJECT);
        inv.setSupplierNif("500100200");
        inv.setInvoiceNumber("FT " + id.toString().substring(0, 4));
        inv.setTotalAmount(total);
        Enterprise enterprise = new Enterprise();
        enterprise.setId(enterpriseId);
        inv.setEnterprise(enterprise);
        return inv;
    }

    private MarkPaidRequestDTO markDto(BigDecimal amount) {
        return new MarkPaidRequestDTO(LocalDate.of(2026, 8, 28), "TRANSFERENCIA", amount, "extrato ABANCA", null);
    }

    // ── deriveStatus (a regra pura) ─────────────────────────────

    @Test
    @DisplayName("deriveStatus: sem pagamentos = UNPAID, abaixo do líquido = PARTIAL, igual = PAID")
    void deriveStatus() {
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), BigDecimal.ZERO)).isEqualTo(PaymentStatus.UNPAID);
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), new BigDecimal("400"))).isEqualTo(PaymentStatus.PARTIAL);
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), new BigDecimal("1000"))).isEqualTo(PaymentStatus.PAID);
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), new BigDecimal("1200"))).isEqualTo(PaymentStatus.PAID);
        // Anulada por inteiro por NC: liquidada sem pagamento — como o filtro "Pagas".
        assertThat(PaymentService.deriveStatus(BigDecimal.ZERO, BigDecimal.ZERO)).isEqualTo(PaymentStatus.PAID);
        assertThat(PaymentService.deriveStatus(BigDecimal.ZERO, null)).isEqualTo(PaymentStatus.PAID);
        // Sem líquido (por rever) continua a não ser paga.
        assertThat(PaymentService.deriveStatus(null, BigDecimal.ZERO)).isEqualTo(PaymentStatus.UNPAID);
    }

    // ── marcar uma fatura ──────────────────────────────────────

    @Test
    @DisplayName("marcar sem valor paga o líquido, regista quem o fez, e a ligação cobre a fatura toda")
    void marcarSemValorPagaOLiquido() {
        when(invoiceRepository.findById(INVOICE_ID))
                .thenReturn(Optional.of(invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000"))));
        when(invoicePaymentRepository.sumPaidByInvoice(INVOICE_ID)).thenReturn(BigDecimal.ZERO);

        PaymentResponseDTO out = service().markAsPaid(INVOICE_ID, markDto(null), null);

        ArgumentCaptor<Payment> payment = ArgumentCaptor.forClass(Payment.class);
        verify(paymentRepository).save(payment.capture());
        assertThat(payment.getValue().getAmount()).isEqualByComparingTo("1000");
        assertThat(payment.getValue().getMethod()).isEqualTo(PaymentMethod.TRANSFERENCIA);
        assertThat(payment.getValue().getRegisteredBy()).isEqualTo(PROFILE_ID);

        ArgumentCaptor<InvoicePayment> link = ArgumentCaptor.forClass(InvoicePayment.class);
        verify(invoicePaymentRepository).save(link.capture());
        assertThat(link.getValue().getAmount()).isEqualByComparingTo("1000");
        assertThat(link.getValue().getInvoice().getId()).isEqualTo(INVOICE_ID);

        assertThat(out.amount()).isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("marcar com um valor abaixo do líquido → a ligação é parcial (PARTIAL deriva daí)")
    void marcarParcial() {
        when(invoiceRepository.findById(INVOICE_ID))
                .thenReturn(Optional.of(invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000"))));
        when(invoicePaymentRepository.sumPaidByInvoice(INVOICE_ID)).thenReturn(BigDecimal.ZERO);

        service().markAsPaid(INVOICE_ID, markDto(new BigDecimal("400")), null);

        ArgumentCaptor<InvoicePayment> link = ArgumentCaptor.forClass(InvoicePayment.class);
        verify(invoicePaymentRepository).save(link.capture());
        assertThat(link.getValue().getAmount()).isEqualByComparingTo("400");
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), new BigDecimal("400")))
                .isEqualTo(PaymentStatus.PARTIAL);
    }

    @Test
    @DisplayName("marcar uma fatura já paga por inteiro → INVOICE_019, nada gravado")
    void marcarJaPaga() {
        when(invoiceRepository.findById(INVOICE_ID))
                .thenReturn(Optional.of(invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000"))));
        when(invoicePaymentRepository.sumPaidByInvoice(INVOICE_ID)).thenReturn(new BigDecimal("1000"));

        assertThatThrownBy(() -> service().markAsPaid(INVOICE_ID, markDto(null), null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_ALREADY_PAID);

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("líquido = total − Σ NC: fatura de 1000 com NC de 100 → o pagamento cobre 900 (PAID)")
    void liquidoComNotaDeCredito() {
        when(invoiceRepository.findById(INVOICE_ID))
                .thenReturn(Optional.of(invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000"))));
        when(invoiceRepository.sumCreditNotesFor(INVOICE_ID)).thenReturn(new BigDecimal("100"));
        when(invoicePaymentRepository.sumPaidByInvoice(INVOICE_ID)).thenReturn(BigDecimal.ZERO);

        service().markAsPaid(INVOICE_ID, markDto(null), null);

        ArgumentCaptor<InvoicePayment> link = ArgumentCaptor.forClass(InvoicePayment.class);
        verify(invoicePaymentRepository).save(link.capture());
        assertThat(link.getValue().getAmount()).isEqualByComparingTo("900");
        assertThat(PaymentService.deriveStatus(new BigDecimal("900"), new BigDecimal("900")))
                .isEqualTo(PaymentStatus.PAID);
    }

    @Test
    @DisplayName("uma nota de crédito não se paga → INVOICE_027")
    void notaDeCreditoNaoSePaga() {
        ConstructionInvoice nc = invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("100"));
        nc.setDocumentType(ConstructionInvoice.DocumentType.CREDIT_NOTE);
        when(invoiceRepository.findById(INVOICE_ID)).thenReturn(Optional.of(nc));

        assertThatThrownBy(() -> service().markAsPaid(INVOICE_ID, markDto(null), null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_IS_CREDIT_NOTE);

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("marcar com um valor acima do que falta → INVOICE_020")
    void marcarAcimaDoQueFalta() {
        when(invoiceRepository.findById(INVOICE_ID))
                .thenReturn(Optional.of(invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000"))));
        when(invoicePaymentRepository.sumPaidByInvoice(INVOICE_ID)).thenReturn(new BigDecimal("800"));

        assertThatThrownBy(() -> service().markAsPaid(INVOICE_ID, markDto(new BigDecimal("300")), null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_EXCEEDS_NET);

        verify(paymentRepository, never()).save(any());
    }

    // ── pagamento agregado ─────────────────────────────────────

    @Test
    @DisplayName("3 faturas da mesma obra, 1 movimento com a soma → 1 pagamento, 3 ligações, created")
    void agregadoBate() {
        UUID i1 = UUID.randomUUID();
        UUID i2 = UUID.randomUUID();
        UUID i3 = UUID.randomUUID();
        List<UUID> ids = List.of(i1, i2, i3);
        when(invoiceRepository.findAllById(ids)).thenReturn(List.of(
                invoice(i1, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i2, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i3, ENTERPRISE_A, new BigDecimal("100"))));
        when(invoicePaymentRepository.sumPaidByInvoices(ids)).thenReturn(List.of());

        AggregatePaymentRequestDTO dto = new AggregatePaymentRequestDTO(
                ids, LocalDate.of(2026, 8, 28), "TRANSFERENCIA", new BigDecimal("300"), null, null);

        AggregatePaymentResultDTO out = service().registerAggregate(dto, null);

        assertThat(out.created()).isTrue();
        assertThat(out.leftOut()).isEmpty();
        verify(paymentRepository).save(any(Payment.class));
        verify(invoicePaymentRepository, times(3)).save(any(InvoicePayment.class));
    }

    @Test
    @DisplayName("movimento menor que a soma → nada gravado, e a resposta diz quais ficam de fora")
    void agregadoNaoBate() {
        UUID i1 = UUID.randomUUID();
        UUID i2 = UUID.randomUUID();
        UUID i3 = UUID.randomUUID();
        List<UUID> ids = List.of(i1, i2, i3);
        when(invoiceRepository.findAllById(ids)).thenReturn(List.of(
                invoice(i1, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i2, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i3, ENTERPRISE_A, new BigDecimal("100"))));
        when(invoicePaymentRepository.sumPaidByInvoices(ids)).thenReturn(List.of());

        AggregatePaymentRequestDTO dto = new AggregatePaymentRequestDTO(
                ids, LocalDate.of(2026, 8, 28), "TRANSFERENCIA", new BigDecimal("250"), null, null);

        AggregatePaymentResultDTO out = service().registerAggregate(dto, null);

        assertThat(out.created()).isFalse();
        assertThat(out.selectedTotal()).isEqualByComparingTo("300");
        assertThat(out.movementAmount()).isEqualByComparingTo("250");
        assertThat(out.leftOut()).extracting(l -> l.invoiceId()).containsExactly(i3);
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("movimento acima da soma → INVOICE_021, nada gravado")
    void agregadoAcimaDaSoma() {
        UUID i1 = UUID.randomUUID();
        UUID i2 = UUID.randomUUID();
        List<UUID> ids = List.of(i1, i2);
        when(invoiceRepository.findAllById(ids)).thenReturn(List.of(
                invoice(i1, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i2, ENTERPRISE_A, new BigDecimal("100"))));
        when(invoicePaymentRepository.sumPaidByInvoices(ids)).thenReturn(List.of());

        AggregatePaymentRequestDTO dto = new AggregatePaymentRequestDTO(
                ids, LocalDate.of(2026, 8, 28), "TRANSFERENCIA", new BigDecimal("250"), null, null);

        assertThatThrownBy(() -> service().registerAggregate(dto, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_SUM_MISMATCH);

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("agregado com faturas de obras diferentes → INVOICE_022")
    void agregadoCrossObra() {
        UUID i1 = UUID.randomUUID();
        UUID i2 = UUID.randomUUID();
        List<UUID> ids = List.of(i1, i2);
        when(invoiceRepository.findAllById(ids)).thenReturn(List.of(
                invoice(i1, ENTERPRISE_A, new BigDecimal("100")),
                invoice(i2, ENTERPRISE_B, new BigDecimal("100"))));

        AggregatePaymentRequestDTO dto = new AggregatePaymentRequestDTO(
                ids, LocalDate.of(2026, 8, 28), "TRANSFERENCIA", new BigDecimal("200"), null, null);

        assertThatThrownBy(() -> service().registerAggregate(dto, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_CROSS_ENTERPRISE);

        verify(paymentRepository, never()).save(any());
    }

    // ── anular ─────────────────────────────────────────────────

    @Test
    @DisplayName("anular apaga as ligações e o pagamento — a fatura volta a UNPAID por derivação")
    void anular() {
        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        payment.setAmount(new BigDecimal("1000"));
        payment.setMethod(PaymentMethod.TRANSFERENCIA);
        payment.setPaidOn(LocalDate.of(2026, 8, 28));
        InvoicePayment link = new InvoicePayment(payment,
                invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000")), new BigDecimal("1000"));
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(invoicePaymentRepository.findByPaymentId(PAYMENT_ID)).thenReturn(List.of(link));

        service().delete(PAYMENT_ID);

        verify(invoicePaymentRepository).deleteAll(List.of(link));
        verify(paymentRepository).delete(payment);
        assertThat(PaymentService.deriveStatus(new BigDecimal("1000"), BigDecimal.ZERO))
                .isEqualTo(PaymentStatus.UNPAID);
    }

    @Test
    @DisplayName("anular um pagamento que não existe → INVOICE_023")
    void anularInexistente() {
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().delete(PAYMENT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_NOT_FOUND);
    }

    // ── o pagamento nas notas ───────────────────────────────────

    @Test
    @DisplayName("writeToNotes junta a frase às notas sem repetir, e anular tira-a")
    void escreverNasNotasEAnular() {
        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        payment.setAmount(new BigDecimal("180.00"));
        payment.setMethod(PaymentMethod.TRANSFERENCIA);
        payment.setPaidOn(LocalDate.of(2026, 8, 28));
        ConstructionInvoice a = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("100.00"));
        ConstructionInvoice b = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("80.00"));
        a.setNotes("Imprimir");
        List<InvoicePayment> links = List.of(new InvoicePayment(payment, a, new BigDecimal("100.00")),
                new InvoicePayment(payment, b, new BigDecimal("80.00")));
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(invoicePaymentRepository.findByPaymentId(PAYMENT_ID)).thenReturn(links);

        service().writeToNotes(PAYMENT_ID);
        service().writeToNotes(PAYMENT_ID);

        assertThat(a.getNotes()).startsWith("Imprimir · Pago por transferência em 28-08-2026, ")
                .endsWith("junto com " + b.getInvoiceNumber());
        assertThat(a.getNotes().split("Pago por")).hasSize(2);
        assertThat(b.getNotes()).endsWith("junto com " + a.getInvoiceNumber());

        service().delete(PAYMENT_ID);

        assertThat(a.getNotes()).isEqualTo("Imprimir");
        assertThat(b.getNotes()).isNull();
    }

    // ── prova a posteriori ──────────────────────────────────────

    private Payment paymentWithLink(String proofKey) {
        Payment payment = new Payment();
        payment.setId(PAYMENT_ID);
        payment.setAmount(new BigDecimal("1000"));
        payment.setMethod(PaymentMethod.TRANSFERENCIA);
        payment.setPaidOn(LocalDate.of(2026, 8, 28));
        if (proofKey != null) {
            payment.setProofBucket("documents");
            payment.setProofKey(proofKey);
            payment.setProofFilename("antigo.pdf");
            payment.setProofMime("application/pdf");
        }
        InvoicePayment link = new InvoicePayment(payment,
                invoice(INVOICE_ID, ENTERPRISE_A, new BigDecimal("1000")), new BigDecimal("1000"));
        when(paymentRepository.findById(PAYMENT_ID)).thenReturn(Optional.of(payment));
        when(invoicePaymentRepository.findByPaymentId(PAYMENT_ID)).thenReturn(List.of(link));
        when(storageService.sanitizeFileName(any())).thenAnswer(call -> call.getArgument(0));
        return payment;
    }

    private static MockMultipartFile pdf(String name) {
        return new MockMultipartFile("proof", name, "application/pdf", new byte[] {1, 2, 3});
    }

    @Test
    @DisplayName("anexar a um pagamento sem prova: sobe para a pasta da obra, nada se apaga")
    void anexarProva() throws Exception {
        Payment payment = paymentWithLink(null);

        PaymentService.ProofChange change = service().replaceProof(PAYMENT_ID, pdf("extrato.pdf"));

        verify(storageService).upload(eq("documents"),
                startsWith("construction-invoices/" + ENTERPRISE_A + "/payments/"), eq("application/pdf"), any());
        verify(storageService, never()).delete(any(), any());
        assertThat(payment.getProofFilename()).isEqualTo("extrato.pdf");
        assertThat(change.previousFilename()).isNull();
    }

    @Test
    @DisplayName("substituir: o ficheiro antigo sai do Storage e o nome dele volta para o log")
    void substituirProva() throws Exception {
        Payment payment = paymentWithLink("construction-invoices/x/payments/abc_antigo.pdf");

        PaymentService.ProofChange change = service().replaceProof(PAYMENT_ID, pdf("novo.pdf"));

        verify(storageService).delete("documents", "construction-invoices/x/payments/abc_antigo.pdf");
        assertThat(payment.getProofFilename()).isEqualTo("novo.pdf");
        assertThat(payment.getProofKey()).isNotEqualTo("construction-invoices/x/payments/abc_antigo.pdf");
        assertThat(change.previousFilename()).isEqualTo("antigo.pdf");
    }

    @Test
    @DisplayName("um tipo recusado não sobe nada e deixa a prova antiga onde estava")
    void substituirComTipoErrado() throws Exception {
        Payment payment = paymentWithLink("construction-invoices/x/payments/abc_antigo.pdf");
        MockMultipartFile word = new MockMultipartFile("proof", "a.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", new byte[] {1});

        assertThatThrownBy(() -> service().replaceProof(PAYMENT_ID, word))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_PROOF_TYPE);
        verify(storageService, never()).upload(any(), any(), any(), any());
        verify(storageService, never()).delete(any(), any());
        assertThat(payment.getProofFilename()).isEqualTo("antigo.pdf");
    }

    @Test
    @DisplayName("sem ficheiro → FILE_008, antes de tocar no pagamento")
    void substituirSemFicheiro() {
        paymentWithLink(null);
        MockMultipartFile vazio = new MockMultipartFile("proof", "x.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> service().replaceProof(PAYMENT_ID, vazio))
                .isInstanceOf(FileUploadException.class)
                .extracting(e -> ((FileUploadException) e).getErrorCode())
                .isEqualTo(ErrorCode.FILE_EMPTY);
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("remover: os campos ficam a null e o ficheiro sai do Storage")
    void removerProva() throws Exception {
        Payment payment = paymentWithLink("construction-invoices/x/payments/abc_antigo.pdf");

        PaymentService.ProofChange change = service().removeProof(PAYMENT_ID);

        verify(storageService).delete("documents", "construction-invoices/x/payments/abc_antigo.pdf");
        assertThat(payment.getProofKey()).isNull();
        assertThat(payment.getProofBucket()).isNull();
        assertThat(payment.getProofFilename()).isNull();
        assertThat(change.previousFilename()).isEqualTo("antigo.pdf");
    }

    @Test
    @DisplayName("remover de um pagamento sem prova não apaga nada — é idempotente")
    void removerSemProva() throws Exception {
        paymentWithLink(null);

        PaymentService.ProofChange change = service().removeProof(PAYMENT_ID);

        verify(storageService, never()).delete(any(), any());
        assertThat(change.previousFilename()).isNull();
    }

    // ── registerAllocated (o pagamento que o recibo cria) ─────────

    @Test
    @DisplayName("registerAllocated: o movimento é a soma das alocações, uma ligação por fatura, sem prova")
    void registerAllocatedSomaAsAlocacoes() throws Exception {
        PaymentService svc = service();
        ConstructionInvoice a = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("100.00"));
        ConstructionInvoice b = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("80.00"));
        when(invoiceRepository.sumCreditNotesFor(any())).thenReturn(BigDecimal.ZERO);
        when(invoicePaymentRepository.sumPaidByInvoices(any())).thenReturn(List.of());
        java.util.LinkedHashMap<ConstructionInvoice, BigDecimal> allocations = new java.util.LinkedHashMap<>();
        allocations.put(a, new BigDecimal("100.00"));
        allocations.put(b, new BigDecimal("50.00"));

        Payment payment = svc.registerAllocated(allocations, LocalDate.of(2026, 11, 20), "TRANSFERENCIA", "lote", "Pago pelo recibo X");

        assertThat(payment.getAmount()).isEqualByComparingTo("150.00");
        assertThat(payment.getProofKey()).isNull();
        verify(invoicePaymentRepository, times(2)).save(any(InvoicePayment.class));
        verify(storageService, never()).upload(any(), any(), any(), any());
    }

    @Test
    @DisplayName("registerAllocated: obras diferentes → INVOICE_022; valor acima do que falta → INVOICE_PAYMENT_EXCEEDS_NET")
    void registerAllocatedRecusa() {
        PaymentService svc = service();
        when(invoiceRepository.sumCreditNotesFor(any())).thenReturn(BigDecimal.ZERO);
        ConstructionInvoice a = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("100.00"));
        ConstructionInvoice b = invoice(UUID.randomUUID(), ENTERPRISE_B, new BigDecimal("80.00"));
        when(invoicePaymentRepository.sumPaidByInvoices(any())).thenReturn(List.of());

        assertThatThrownBy(() -> svc.registerAllocated(
                java.util.Map.of(a, new BigDecimal("1"), b, new BigDecimal("1")), LocalDate.now(), "TRANSFERENCIA", null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_CROSS_ENTERPRISE);

        assertThatThrownBy(() -> svc.registerAllocated(
                java.util.Map.of(a, new BigDecimal("100.01")), LocalDate.now(), "TRANSFERENCIA", null, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.INVOICE_PAYMENT_EXCEEDS_NET);
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("netAmounts: total − Σ NC numa query, e uma fatura sem total fica de fora")
    void netAmountsEmLote() {
        PaymentService svc = service();
        ConstructionInvoice a = invoice(UUID.randomUUID(), ENTERPRISE_A, new BigDecimal("100.00"));
        ConstructionInvoice semTotal = invoice(UUID.randomUUID(), ENTERPRISE_A, null);
        ConstructionInvoice nc = new ConstructionInvoice();
        nc.setRelatedInvoiceId(a.getId());
        nc.setTotalAmount(new BigDecimal("30.00"));
        when(invoiceRepository.findCreditNotesForAll(any())).thenReturn(List.of(nc));

        java.util.Map<UUID, BigDecimal> net = svc.netAmounts(List.of(a, semTotal));

        assertThat(net).containsOnlyKeys(a.getId());
        assertThat(net.get(a.getId())).isEqualByComparingTo("70.00");
    }
}
