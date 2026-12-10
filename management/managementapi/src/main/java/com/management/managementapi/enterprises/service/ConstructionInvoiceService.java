package com.management.managementapi.enterprises.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.management.managementapi.dto.activity.ActivityLogCreateDTO;
import com.management.managementapi.cashsheet.repository.CashSheetLineRepository;
import com.management.managementapi.config.CacheConfig;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.dto.invoice.request.ConstructionInvoiceUpsertDTO;
import com.management.managementapi.enterprises.dto.invoice.request.CreditNoteCreateDTO;
import com.management.managementapi.enterprises.dto.invoice.request.GlobalInvoiceSearchFilter;
import com.management.managementapi.enterprises.dto.invoice.request.InvoiceSearchFilter;
import com.management.managementapi.enterprises.dto.invoice.request.OutstandingFilter;
import com.management.managementapi.enterprises.dto.invoice.request.CreditNoteExpenseLineDTO;
import com.management.managementapi.enterprises.dto.invoice.request.InvoiceRegisterDTO;
import com.management.managementapi.enterprises.dto.invoice.request.InvoiceTransferDTO;
import com.management.managementapi.enterprises.dto.invoice.response.ConstructionInvoiceResponseDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceLotMovePreviewDTO;
import com.management.managementapi.enterprises.dto.invoice.request.InvoiceSplitLineDTO;
import com.management.managementapi.enterprises.dto.invoice.response.BatchAllocateResultDTO;
import com.management.managementapi.enterprises.dto.invoice.response.CreditNoteRefDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceAllocationDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceTransferResultDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceTransferSummaryDTO;
import com.management.managementapi.enterprises.dto.invoice.response.RubricSuggestionDTO;
import com.management.managementapi.enterprises.dto.invoice.response.CreditNoteSplitPreviewDTO;
import com.management.managementapi.enterprises.dto.invoice.response.DuplicateInvoiceRefDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceDocumentDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoicePreviewResultDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceSearchResultDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceUploadResultDTO;
import com.management.managementapi.enterprises.dto.invoice.response.OutstandingByUrgencyDTO;
import com.management.managementapi.enterprises.dto.invoice.response.OutstandingSupplierDTO;
import com.management.managementapi.enterprises.dto.invoice.response.OutstandingInvoicesSummaryDTO;
import com.management.managementapi.enterprises.dto.invoice.response.InvoiceTotalsSummaryDTO;
import com.management.managementapi.enterprises.dto.invoice.response.PendingInvoicesSummaryDTO;
import com.management.managementapi.enterprises.dto.invoice.response.ProposedExpenseDTO;
import com.management.managementapi.enterprises.dto.payment.InvoicePaymentSummaryDTO;
import com.management.managementapi.enterprises.model.BudgetRowKind;
import com.management.managementapi.enterprises.model.ConstructionBudget;
import com.management.managementapi.enterprises.model.ConstructionBudgetItem;
import com.management.managementapi.enterprises.model.ConstructionExpense;
import com.management.managementapi.enterprises.model.ConstructionInvoice;
import com.management.managementapi.enterprises.model.ConstructionInvoiceDocument;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.model.InvoiceDueDate;
import com.management.managementapi.enterprises.model.enums.PaymentStatus;
import com.management.managementapi.enterprises.model.Supplier;
import com.management.managementapi.enterprises.repository.ConstructionBudgetItemRepository;
import com.management.managementapi.enterprises.repository.ConstructionBudgetRepository;
import com.management.managementapi.enterprises.repository.ConstructionExpenseRepository;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceDocumentRepository;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceRepository;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.enterprises.repository.SupplierRepository;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.exeption.FileUploadException;
import com.management.managementapi.exeption.ResourceNotFoundException;
import com.management.managementapi.exeption.StorageException;
import com.management.managementapi.integrations.supabase.SignedUrlService;
import com.management.managementapi.integrations.supabase.SupabaseStorageService;
import com.management.managementapi.model.Profile;
import com.management.managementapi.model.enums.AccountStatus;
import com.management.managementapi.model.enums.ActivityType;
import com.management.managementapi.model.enums.EntityType;
import com.management.managementapi.model.enums.ProfileRole;
import com.management.managementapi.notifications.model.Notification;
import com.management.managementapi.notifications.service.NotificationService;
import com.management.managementapi.repository.ActivityLogRepository;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.security.AuthContext;
import com.management.managementapi.service.ActivityLogService;
import com.management.managementapi.service.attendance.AttendanceZone;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Faturas de obra: o documento e a sua afetação a uma rubrica.
 *
 * O ponto de partida desta classe é que <b>registar e classificar são momentos
 * diferentes</b>. Quem chega da obra com quinze faturas carrega-as todas de uma
 * vez, sem decidir nada; a classificação faz-se depois, na caixa de entrada.
 * Daí que {@link #upload} nunca falhe por dados em falta e que a exigência de
 * data e total só apareça em {@link #allocate}.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ConstructionInvoiceService {

    private static final Set<String> INVOICE_MIME = Set.of(
            "application/pdf", "image/jpeg", "image/jpg", "image/png");
    private static final long MAX_INVOICE_BYTES = 25L * 1024 * 1024; // 25 MB
    private static final String BUCKET = "documents";

    private final ConstructionInvoiceRepository repository;
    private final ConstructionInvoiceDocumentRepository documentRepository;
    private final ConstructionExpenseRepository expenseRepository;
    private final ConstructionBudgetItemRepository budgetItemRepository;
    private final ConstructionBudgetRepository budgetRepository;
    private final EnterpriseRepository enterpriseRepository;
    private final SupplierRepository supplierRepository;
    private final ProfileRepository profileRepository;
    private final SupabaseStorageService storageService;
    private final SignedUrlService signedUrls;
    private final AtInvoiceQrService qrService;
    private final InvoiceThumbnailService thumbnailService;
    private final InvoiceCompressionService compressionService;
    private final AuthContext authContext;
    private final NotificationService notifications;
    private final PaymentService paymentService;
    private final SupplierReceiptService supplierReceiptService;
    private final ActivityLogService activityLogService;
    private final ActivityLogRepository activityLogRepository;
    private final ObjectMapper objectMapper;
    /** Só para o filtro "carregada em": um dia de calendário é o de Lisboa, não o de UTC. */
    private final AttendanceZone zone;
    /** Apagar uma fatura paga por uma folha de caixa apaga esse pagamento e desassocia a linha. */
    private final CashSheetLineRepository cashSheetLineRepository;

    // ── carregar ──────────────────────────────────────────────

    /**
     * Lê o QR e verifica duplicados sem gravar nada — o "Enviar" do
     * carregamento em duas fases. Primeiro mostra-se o que cada ficheiro
     * trouxe (e se colide com uma fatura já registada), só depois é que
     * {@link #upload} grava de facto. Não toca no Storage nem na base de
     * dados: por isso corre em transação só de leitura, e pode chamar-se
     * quantas vezes for preciso sem custar nada.
     */
    @Transactional(readOnly = true)
    public InvoicePreviewResultDTO preview(UUID enterpriseId, String scopeValue, MultipartFile file) {
        ConstructionInvoice.Scope scope = scopeOrProject(scopeValue);
        Enterprise enterprise = resolveEnterpriseFor(scope, enterpriseId);

        validateFile(file);
        byte[] original = readBytes(file);
        String mime = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");

        // Fatura de trabalho, nunca gravada — só para reaproveitar a mesma
        // lógica de leitura do QR e de deteção de duplicado que o upload usa.
        ConstructionInvoice draft = new ConstructionInvoice();
        draft.setEnterprise(enterprise);
        String checksum = sha256Hex(original);

        Optional<AtInvoiceQrService.AtInvoiceData> qr = qrService.read(original, mime);
        qr.ifPresent(data -> applyQrData(draft, data));

        boolean duplicate = false;
        String duplicateMessage = null;
        try {
            rejectIfDuplicate(draft, checksum);
        } catch (BusinessException e) {
            duplicate = true;
            duplicateMessage = e.getMessage();
        }

        return new InvoicePreviewResultDTO(
                qr.isPresent(),
                duplicate,
                duplicateMessage,
                draft.getSupplierName(),
                draft.getSupplierNif(),
                draft.getInvoiceNumber(),
                draft.getInvoiceDate(),
                draft.getTotalAmount(),
                draft.needsReview(),
                qr.map(AtInvoiceQrService.AtInvoiceData::documentType).orElse(null),
                qr.map(AtInvoiceQrService.AtInvoiceData::warnings).orElse(List.of()));
    }

    /**
     * Cria uma fatura a partir do ficheiro: lê o QR da AT, gera a miniatura e
     * grava. É o "Guardar" do carregamento em duas fases — o cliente já
     * mostrou o resultado de {@link #preview} antes de chegar aqui, mas este
     * método relê e revalida tudo de novo: nunca confia cegamente no que foi
     * mostrado, porque outra fatura pode ter entrado entretanto.
     *
     * Nunca rejeita por falta de dados. Sem QR legível a fatura entra na mesma,
     * marcada como "por rever", e alguém completa os campos mais tarde.
     *
     * O QR lê-se sempre do ficheiro <b>original</b>, antes de qualquer
     * compressão — ver {@link InvoiceCompressionService}. Comprimir primeiro
     * já custou faturas que liam bem em qualidade total.
     */
    public InvoiceUploadResultDTO upload(UUID enterpriseId, String scopeValue, UUID budgetId, MultipartFile file) {
        ConstructionInvoice.Scope scope = scopeOrProject(scopeValue);
        Enterprise enterprise = resolveEnterpriseFor(scope, enterpriseId);

        validateFile(file);
        byte[] original = readBytes(file);
        String mime = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");

        ConstructionInvoice invoice = new ConstructionInvoice();
        invoice.setScope(scope);
        invoice.setEnterprise(enterprise);
        // O lote escolhido no carregamento; sem ele fica como antes, por classificar.
        if (budgetId != null) {
            if (scope != ConstructionInvoice.Scope.PROJECT) {
                throw new BusinessException(ErrorCode.INVOICE_SCOPE_NOT_ALLOCATABLE);
            }
            invoice.setBudget(liveLotOf(enterprise.getId(), budgetId));
        }
        String checksum = sha256Hex(original);
        authContext.currentProfileId().ifPresent(invoice::setCreatedBy);

        Optional<AtInvoiceQrService.AtInvoiceData> qr = qrService.read(original, mime);
        qr.ifPresent(data -> applyQrData(invoice, data));

        rejectIfDuplicate(invoice, checksum);

        StoredContent stored = compressIfReadable(original, mime, file.getOriginalFilename(), qr.isPresent());
        // A fatura grava-se primeiro: o documento precisa do id dela para a FK.
        ConstructionInvoice saved = repository.save(invoice);
        addDocument(saved, enterpriseId, stored, checksum, (long) original.length);

        // Sem aviso de "por classificar": era spam. A lista de faturas por classificar chega.

        return new InvoiceUploadResultDTO(
                toResponseDTO(saved, false),
                qr.isPresent(),
                List.of(),
                qr.map(AtInvoiceQrService.AtInvoiceData::warnings).orElse(List.of()));
    }

    /**
     * Regista uma fatura <b>sem ficheiro</b>: a que está por pedir, por
     * imprimir, ou que só existe em papel. Até à V24 isto não era possível — o
     * ficheiro era obrigatório — e por isso este trabalho ficava todo no Excel.
     *
     * O documento junta-se depois, por {@link #addDocument}.
     */
    public ConstructionInvoiceResponseDTO register(InvoiceRegisterDTO dto) {
        ConstructionInvoice.Scope scope = parseScope(dto.scope());

        ConstructionInvoice invoice = new ConstructionInvoice();
        invoice.setScope(scope);
        invoice.setEnterprise(resolveEnterpriseFor(scope, dto.enterpriseId()));
        invoice.setSupplierName(trimToNull(dto.supplierName()));
        invoice.setSupplierNif(trimToNull(dto.supplierNif()));
        invoice.setInvoiceNumber(trimToNull(dto.invoiceNumber()));
        invoice.setInvoiceAtcud(trimToNull(dto.invoiceAtcud()));
        invoice.setInvoiceDate(dto.invoiceDate());
        invoice.setTotalAmount(dto.totalAmount());
        invoice.setDescription(trimToNull(dto.description()));
        invoice.setPossibleEnterprises(trimToNull(dto.possibleEnterprises()));
        invoice.setAskWhom(trimToNull(dto.askWhom()));
        invoice.setNotes(trimToNull(dto.notes()));
        invoice.setDocumentStatus(registerStatus(dto.documentStatus()));
        authContext.currentProfileId().ifPresent(invoice::setCreatedBy);

        // Sem ficheiro não há checksum, mas o ATCUD e o par (NIF, número) podem
        // vir escritos à mão — e são globais desde a V29.
        rejectIfDuplicate(invoice, null);

        return toResponseDTO(repository.save(invoice), false);
    }

    // ── notas de crédito (fase 3) ─────────────────────────────

    /**
     * Regista uma nota de crédito a partir de uma fatura já lançada.
     *
     * A NC vive na mesma tabela ({@code document_type = CREDIT_NOTE},
     * {@code related_invoice_id} = a origem). Herda o âmbito e a obra da origem;
     * o NIF herda por omissão e um NIF diferente grava com aviso, não bloqueia
     * (há grupos que faturam com NIFs diferentes). Sem NC de NC: a origem tem
     * de ser um {@code INVOICE}.
     *
     * As despesas negativas — na proporção da fatura de origem — vêm já
     * confirmadas em {@code dto.expenses()} (0 ou 1 linha na fase 3); a proposta
     * calcula-se em {@link #previewCreditNoteSplit(UUID, java.math.BigDecimal)}.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionInvoiceResponseDTO createCreditNote(UUID originId, CreditNoteCreateDTO dto) {
        ConstructionInvoice origin = getById(originId);
        if (origin.getDocumentType() != ConstructionInvoice.DocumentType.INVOICE) {
            throw new BusinessException(ErrorCode.INVOICE_CREDIT_NOTE_TARGET_NOT_INVOICE);
        }

        ConstructionInvoice creditNote = new ConstructionInvoice();
        creditNote.setDocumentType(ConstructionInvoice.DocumentType.CREDIT_NOTE);
        creditNote.setRelatedInvoiceId(originId);
        creditNote.setScope(origin.getScope());
        creditNote.setEnterprise(origin.getEnterprise());

        String nif = trimToNull(dto.supplierNif());
        creditNote.setSupplierNif(nif != null ? nif : origin.getSupplierNif());
        creditNote.setSupplierName(origin.getSupplierName());
        creditNote.setInvoiceNumber(trimToNull(dto.invoiceNumber()));
        creditNote.setInvoiceAtcud(trimToNull(dto.invoiceAtcud()));
        creditNote.setInvoiceDate(dto.invoiceDate());
        creditNote.setTotalAmount(dto.totalAmount());
        creditNote.setDescription(trimToNull(dto.description()));
        creditNote.setNotes(trimToNull(dto.notes()));
        creditNote.setDocumentStatus(registerStatus(dto.documentStatus()));
        authContext.currentProfileId().ifPresent(creditNote::setCreatedBy);

        if (nif != null && origin.getSupplierNif() != null && !nif.equals(origin.getSupplierNif())) {
            log.info("Nota de crédito com NIF {} diferente do da fatura de origem {} ({}) — gravada na mesma",
                    nif, originId, origin.getSupplierNif());
        }

        rejectIfDuplicate(creditNote, null);
        ConstructionInvoice saved = repository.save(creditNote);

        applyCreditNoteExpenses(saved, origin, dto.expenses());

        return toResponseDTO(saved, false);
    }

    /**
     * A proposta de repartição negativa: uma linha por despesa da fatura de
     * origem, {@code amount = -(valor da NC × despesa / total da origem)}, com a
     * última a absorver o arredondamento. Nada é gravado.
     *
     * Foi escrito na fase 3 já a iterar sobre uma lista, para o dia em que a
     * origem pudesse ter várias despesas. A {@code V32} é esse dia: uma NC de 100
     * sobre uma fatura de 1000 repartida 70/30 propõe agora −70/−30 sozinha.
     */
    @Transactional(readOnly = true)
    public CreditNoteSplitPreviewDTO previewCreditNoteSplit(UUID originId, BigDecimal creditNoteTotal) {
        ConstructionInvoice origin = getById(originId);
        if (origin.getDocumentType() != ConstructionInvoice.DocumentType.INVOICE) {
            throw new BusinessException(ErrorCode.INVOICE_CREDIT_NOTE_TARGET_NOT_INVOICE);
        }

        List<ConstructionExpense> originExpenses =
                expenseRepository.findByInvoiceIdOrderByCreatedAtAsc(originId);
        BigDecimal ncTotal = creditNoteTotal == null ? BigDecimal.ZERO : creditNoteTotal.abs();

        if (originExpenses.isEmpty() || ncTotal.signum() == 0
                || origin.getTotalAmount() == null || origin.getTotalAmount().signum() == 0) {
            return new CreditNoteSplitPreviewDTO(!originExpenses.isEmpty(), BigDecimal.ZERO, List.of());
        }

        List<ProposedExpenseDTO> lines = new ArrayList<>();
        BigDecimal allocated = BigDecimal.ZERO;
        for (int i = 0; i < originExpenses.size(); i++) {
            ConstructionExpense origExpense = originExpenses.get(i);
            ConstructionBudgetItem item = origExpense.getBudgetItem();
            BigDecimal share = i == originExpenses.size() - 1
                    ? ncTotal.subtract(allocated)
                    : ncTotal.multiply(origExpense.getTotalPrice())
                            .divide(origin.getTotalAmount(), 2, RoundingMode.HALF_UP);
            allocated = allocated.add(share);
            lines.add(new ProposedExpenseDTO(item.getId(), item.getCode(), item.getName(), share.negate()));
        }
        return new CreditNoteSplitPreviewDTO(true, ncTotal.negate(), lines);
    }

    private void applyCreditNoteExpenses(ConstructionInvoice creditNote, ConstructionInvoice origin,
                                         List<CreditNoteExpenseLineDTO> lines) {
        if (lines == null || lines.isEmpty()) {
            return;
        }
        // Repartir uma NC por N rubricas é legítimo desde a V32 (antes disto era
        // um INVOICE_028). A soma continua a **não** ser imposta aqui: a fase 3
        // decidiu que uma repartição desalinhada avisa e grava, porque a NC
        // corrige uma fatura que já pode estar torta e ninguém ganha em ficar
        // preso. O `split` de uma fatura, esse, recusa — ver `splitInvoice`.
        LocalDate expenseDate = creditNote.getInvoiceDate() != null ? creditNote.getInvoiceDate()
                : origin.getInvoiceDate() != null ? origin.getInvoiceDate()
                : LocalDate.now();

        for (CreditNoteExpenseLineDTO line : lines) {
            ConstructionBudgetItem item = budgetItemRepository.findById(line.budgetItemId())
                    .filter(candidate -> !candidate.isDeleted())
                    .orElseThrow(() -> new BusinessException(ErrorCode.EXPENSE_BUDGET_ITEM_NOT_FOUND));
            if (origin.getEnterpriseId() == null
                    || !item.getEnterprise().getId().equals(origin.getEnterpriseId())) {
                throw new BusinessException(ErrorCode.INVOICE_ITEM_OTHER_ENTERPRISE);
            }

            ConstructionExpense expense = new ConstructionExpense();
            expense.setInvoice(creditNote);
            expense.setBudgetItem(item);
            expense.setName(firstNonBlank(creditNote.getInvoiceNumber(), "Nota de crédito"));
            expense.setExpenseDate(expenseDate);
            // Sempre negativo: uma NC abate, não acrescenta.
            expense.setTotalPrice(line.amount().abs().negate());
            expense.setDescription(creditNote.getNotes());
            authContext.currentProfileId().ifPresent(expense::setCreatedBy);
            expenseRepository.save(expense);
        }
    }

    // ── transferências (fase 5) ───────────────────────────────

    /**
     * Move uma fatura de âmbito/obra. Nunca é edição direta: a razão é
     * obrigatória e a repartição antiga (a da fatura e a das notas de crédito
     * ligadas) fica no {@code activity_log} <b>antes</b> de as despesas serem
     * apagadas — daí a escrita síncrona, não o {@link com.management.managementapi.service.ActivityLogger}
     * assíncrono.
     *
     * As notas de crédito seguem a fatura (mesmo âmbito, mesma obra, despesas
     * apagadas). Documentos e pagamentos ficam presos pela FK {@code invoice_id}
     * — não há nada a mover, e um pagamento agregado que passe a atravessar obras
     * é aceite: o invariante "mesma obra" do {@code registerAggregate} só vale à
     * criação, e as somas por obra usam o valor por fatura. Ver
     * docs/faturas-modelo-alvo.md §4.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public InvoiceTransferResultDTO transfer(UUID id, InvoiceTransferDTO dto) {
        ConstructionInvoice invoice = getById(id);
        if (invoice.getDocumentType() == ConstructionInvoice.DocumentType.CREDIT_NOTE) {
            throw new BusinessException(ErrorCode.INVOICE_TRANSFER_CREDIT_NOTE);
        }
        String reason = trimToNull(dto.reason());
        if (reason == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "A transferência precisa de uma razão.");
        }

        ConstructionInvoice.Scope targetScope = parseScope(dto.targetScope());
        Enterprise targetEnterprise = resolveEnterpriseFor(targetScope, dto.targetEnterpriseId());

        ConstructionInvoice.Scope fromScope = invoice.getScope();
        UUID fromEnterpriseId = invoice.getEnterpriseId();
        UUID toEnterpriseId = targetEnterprise == null ? null : targetEnterprise.getId();
        if (dto.targetBudgetId() != null && targetEnterprise == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "O lote só se escolhe com destino numa obra.");
        }
        ConstructionBudget targetLot = dto.targetBudgetId() == null ? null
                : liveLotOf(targetEnterprise.getId(), dto.targetBudgetId());
        // Mesma obra só é "mesmo destino" se o lote também não muda — a comparação
        // ignorava o lote e mudar do lote 4 para o 5 dava INVOICE_032 (2026-11-15).
        boolean sameProject = fromScope == targetScope && Objects.equals(fromEnterpriseId, toEnterpriseId);
        if (sameProject && (targetLot == null || targetLot.getId().equals(invoice.getBudgetId()))) {
            throw new BusinessException(ErrorCode.INVOICE_TRANSFER_SAME_TARGET);
        }
        // Mudar de lote não sai da obra — a regra da obra de teste (não meter lá
        // faturas reais) não se aplica, e dentro de uma obra de teste é legítimo.
        if (sameProject) {
            return moveLot(invoice, targetLot, reason, Boolean.TRUE.equals(dto.keepRubrics()));
        }
        if (targetEnterprise != null && Boolean.TRUE.equals(targetEnterprise.getIsTest())) {
            throw new BusinessException(ErrorCode.INVOICE_TRANSFER_TEST_TARGET);
        }

        List<ConstructionInvoice> creditNotes = repository.findCreditNotesFor(id);
        List<ConstructionExpense> invoiceAllocations = findAllocations(id);
        boolean hadPayments = !paymentService.paymentsForInvoice(id, false).isEmpty();

        // 1. Snapshot antes de apagar — fatura e cada NC.
        Map<String, List<AllocationSnapshot>> oldAllocations = new LinkedHashMap<>();
        oldAllocations.put(id.toString(), snapshotAllocations(invoiceAllocations));
        for (ConstructionInvoice creditNote : creditNotes) {
            oldAllocations.put(creditNote.getId().toString(),
                    snapshotAllocations(findAllocations(creditNote.getId())));
        }

        // 2. Grava o log já (mesma transação): se a transferência falhar a
        //    seguir, o rollback leva o log também — nunca fica um registo de uma
        //    transferência que não aconteceu.
        writeTransferLog(invoice, fromScope, fromEnterpriseId, targetScope, targetEnterprise,
                lotName(invoice.getBudget()), lotName(targetLot), false, reason, oldAllocations);

        // 3. Apaga as despesas (fatura + NC): sem obra não há rubrica a que pertençam.
        expenseRepository.deleteAll(invoiceAllocations);
        for (ConstructionInvoice creditNote : creditNotes) {
            expenseRepository.deleteAll(findAllocations(creditNote.getId()));
        }

        // 4. Move o âmbito/obra da fatura e das NC.
        applyScope(invoice, targetScope, targetEnterprise, targetLot);
        for (ConstructionInvoice creditNote : creditNotes) {
            applyScope(creditNote, targetScope, targetEnterprise, targetLot);
            repository.save(creditNote);
        }
        ConstructionInvoice saved = repository.save(invoice);

        boolean suggestIncident = !invoiceAllocations.isEmpty() || !creditNotes.isEmpty() || hadPayments;
        return new InvoiceTransferResultDTO(toResponseDTO(saved, true), suggestIncident);
    }

    /**
     * Muda a fatura (e as NC ligadas) de lote sem sair da obra. Com
     * {@code keepRubrics} cada despesa passa para a rubrica com o mesmo código
     * no lote de destino — a mesma linha, só com outra rubrica; sem ele, as
     * despesas apagam-se e a fatura fica por associar no lote novo. Em ambos
     * os casos a repartição antiga fica no log, como numa transferência.
     */
    private InvoiceTransferResultDTO moveLot(ConstructionInvoice invoice, ConstructionBudget targetLot,
                                             String reason, boolean keepRubrics) {
        List<ConstructionInvoice> creditNotes = repository.findCreditNotesFor(invoice.getId());
        Map<String, List<ConstructionExpense>> allocationsByDoc = new LinkedHashMap<>();
        allocationsByDoc.put(invoice.getId().toString(), findAllocations(invoice.getId()));
        for (ConstructionInvoice creditNote : creditNotes) {
            allocationsByDoc.put(creditNote.getId().toString(), findAllocations(creditNote.getId()));
        }
        List<ConstructionExpense> all = allocationsByDoc.values().stream().flatMap(List::stream).toList();

        Map<UUID, ConstructionBudgetItem> matches = matchInLot(all, targetLot.getId());
        boolean keep = keepRubrics && !all.isEmpty();
        if (keep && matches.size() < all.size()) {
            throw new BusinessException(ErrorCode.INVOICE_LOT_RUBRICS_MISSING);
        }

        Map<String, List<AllocationSnapshot>> oldAllocations = new LinkedHashMap<>();
        allocationsByDoc.forEach((docId, allocations) -> oldAllocations.put(docId, snapshotAllocations(allocations)));
        Enterprise enterprise = invoice.getEnterprise();
        writeTransferLog(invoice, invoice.getScope(), enterprise.getId(), invoice.getScope(), enterprise,
                lotName(invoice.getBudget()), lotName(targetLot), keep, reason, oldAllocations);

        if (keep) {
            all.forEach(expense -> expense.setBudgetItem(matches.get(expense.getId())));
            expenseRepository.saveAll(all);
        } else {
            allocationsByDoc.values().forEach(expenseRepository::deleteAll);
        }

        for (ConstructionInvoice creditNote : creditNotes) {
            creditNote.setBudget(targetLot);
            repository.save(creditNote);
        }
        invoice.setBudget(targetLot);
        ConstructionInvoice saved = repository.save(invoice);
        // Dentro da mesma obra não há pagamentos nem NC fora do sítio — nada a propor.
        return new InvoiceTransferResultDTO(toResponseDTO(saved, true), false);
    }

    /**
     * Antes de mudar de lote: que rubrica do destino corresponde a cada despesa.
     * Não escreve nada — serve ao modal para decidir se pergunta "a rubrica
     * continua a ser a mesma?".
     */
    @Transactional(readOnly = true)
    public InvoiceLotMovePreviewDTO lotMovePreview(UUID invoiceId, UUID targetBudgetId) {
        ConstructionInvoice invoice = getById(invoiceId);
        if (invoice.getEnterpriseId() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "A fatura não está numa obra.");
        }
        ConstructionBudget targetLot = liveLotOf(invoice.getEnterpriseId(), targetBudgetId);

        List<ConstructionExpense> invoiceAllocations = findAllocations(invoiceId);
        List<ConstructionExpense> creditNoteAllocations = repository.findCreditNotesFor(invoiceId).stream()
                .flatMap(creditNote -> findAllocations(creditNote.getId()).stream())
                .toList();
        List<ConstructionExpense> all = new ArrayList<>(invoiceAllocations);
        all.addAll(creditNoteAllocations);
        Map<UUID, ConstructionBudgetItem> matches = matchInLot(all, targetLot.getId());

        List<InvoiceLotMovePreviewDTO.Line> lines = all.stream()
                .map(expense -> {
                    ConstructionBudgetItem from = expense.getBudgetItem();
                    ConstructionBudgetItem to = matches.get(expense.getId());
                    return new InvoiceLotMovePreviewDTO.Line(
                            creditNoteAllocations.contains(expense),
                            from == null ? null : from.getCode(),
                            from == null ? null : from.getName(),
                            expense.getTotalPrice(),
                            to == null ? null : to.getId(),
                            to == null ? null : to.getCode(),
                            to == null ? null : to.getName());
                })
                .toList();
        return new InvoiceLotMovePreviewDTO(!all.isEmpty() && matches.size() == all.size(), lines);
    }

    /**
     * Para cada despesa, a rubrica com o mesmo código no lote dado — o código é
     * único por lote ({@code uq_budget_item_code}, V39). Só entram as que
     * aceitam despesas; as sem código ou sem par ficam de fora do mapa.
     */
    private Map<UUID, ConstructionBudgetItem> matchInLot(List<ConstructionExpense> expenses, UUID lotId) {
        Map<String, Optional<ConstructionBudgetItem>> byCode = new HashMap<>();
        Map<UUID, ConstructionBudgetItem> matches = new HashMap<>();
        for (ConstructionExpense expense : expenses) {
            ConstructionBudgetItem from = expense.getBudgetItem();
            String code = from == null ? null : trimToNull(from.getCode());
            if (code == null) {
                continue;
            }
            byCode.computeIfAbsent(code, c -> budgetItemRepository.findByBudgetIdAndCode(lotId, c)
                            .filter(item -> item.getRowKind().acceptsExpenses()))
                    .ifPresent(item -> matches.put(expense.getId(), item));
        }
        return matches;
    }

    private static String lotName(ConstructionBudget lot) {
        return lot == null ? null : lot.getName();
    }

    private void applyScope(ConstructionInvoice invoice, ConstructionInvoice.Scope scope, Enterprise enterprise,
                            ConstructionBudget chosenLot) {
        invoice.setScope(scope);
        invoice.setEnterprise(enterprise); // null em COMPANY/UNIDENTIFIED — o check ck_invoice_scope_enterprise
        // O lote é da obra de origem: muda com ela. O escolhido no modal, se houver;
        // senão só numa obra de um lote é que se deduz.
        List<ConstructionBudget> lots = enterprise == null || chosenLot != null ? List.of() : liveLotsOf(enterprise.getId());
        invoice.setBudget(chosenLot != null ? chosenLot : lots.size() == 1 ? lots.get(0) : null);
        if (scope != ConstructionInvoice.Scope.UNIDENTIFIED) {
            invoice.setPossibleEnterprises(null);
            invoice.setAskWhom(null);
        }
    }

    private List<AllocationSnapshot> snapshotAllocations(List<ConstructionExpense> allocations) {
        return allocations.stream()
                .map(expense -> {
                    ConstructionBudgetItem item = expense.getBudgetItem();
                    return new AllocationSnapshot(
                            item == null ? null : item.getId(),
                            item == null ? null : item.getCode(),
                            item == null ? null : item.getName(),
                            expense.getTotalPrice());
                })
                .toList();
    }

    private void writeTransferLog(ConstructionInvoice invoice,
                                  ConstructionInvoice.Scope fromScope, UUID fromEnterpriseId,
                                  ConstructionInvoice.Scope toScope, Enterprise toEnterprise,
                                  String fromLotName, String toLotName, boolean keptRubrics,
                                  String reason, Map<String, List<AllocationSnapshot>> oldAllocations) {
        String fromName = fromEnterpriseId == null ? null : enterpriseName(fromEnterpriseId);
        String toName = toEnterprise == null ? null : toEnterprise.getName();
        TransferMetadata meta = new TransferMetadata(
                fromScope.name(), fromEnterpriseId, fromName,
                toScope.name(), toEnterprise == null ? null : toEnterprise.getId(), toName,
                fromLotName, toLotName, keptRubrics,
                reason, oldAllocations);
        String json;
        try {
            json = objectMapper.writeValueAsString(meta);
        } catch (JsonProcessingException e) {
            // Não deixar a serialização do log rebentar a transferência — mas
            // registá-lo: um log sem metadata perde a repartição antiga.
            log.warn("Não foi possível serializar o metadata da transferência da fatura {}: {}",
                    invoice.getId(), e.getMessage());
            json = null;
        }
        UUID userId = authContext.currentProfileId()
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCESS_DENIED));
        String userName = authContext.currentUserName().orElse("(desconhecido)");
        String label = (fromName != null ? fromName : fromScope.name()) + withLot(fromLotName)
                + " → " + (toName != null ? toName : toScope.name()) + withLot(toLotName);
        activityLogService.createActivity(new ActivityLogCreateDTO(
                userId, userName, ActivityType.TRANSFER,
                EntityType.CONSTRUCTION_INVOICE, invoice.getId(), descreveFatura(invoice),
                "Transferida: " + label, json, null, null));
    }

    /** As transferências desta fatura, da mais recente para a mais antiga. Só no detalhe. */
    private List<InvoiceTransferSummaryDTO> loadTransfers(UUID invoiceId) {
        return activityLogRepository
                .findByEntityTypeAndEntityIdOrderByCreatedAtDesc(EntityType.CONSTRUCTION_INVOICE, invoiceId)
                .stream()
                .filter(entry -> entry.getActivityType() == ActivityType.TRANSFER && entry.getMetadata() != null)
                .map(entry -> {
                    try {
                        TransferMetadata meta = objectMapper.readValue(entry.getMetadata(), TransferMetadata.class);
                        return new InvoiceTransferSummaryDTO(
                                entry.getCreatedAt(),
                                meta.fromScope(), meta.fromEnterpriseId(), meta.fromEnterpriseName(),
                                meta.toScope(), meta.toEnterpriseId(), meta.toEnterpriseName(),
                                meta.fromLotName(), meta.toLotName(),
                                meta.reason(), entry.getUserName());
                    } catch (JsonProcessingException e) {
                        log.warn("activity_log {} com metadata de transferência ilegível: {}",
                                entry.getId(), e.getMessage());
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }

    private String enterpriseName(UUID enterpriseId) {
        return enterpriseRepository.findById(enterpriseId).map(Enterprise::getName).orElse(null);
    }

    private static String withLot(String lotName) {
        return lotName == null ? "" : " (" + lotName + ")";
    }

    /** Os campos de lote vêm a null nas entradas anteriores a 2026-11-15. */
    private record TransferMetadata(
            String fromScope, UUID fromEnterpriseId, String fromEnterpriseName,
            String toScope, UUID toEnterpriseId, String toEnterpriseName,
            String fromLotName, String toLotName, Boolean keptRubrics,
            String reason,
            Map<String, List<AllocationSnapshot>> oldAllocations) {}

    private record AllocationSnapshot(
            UUID budgetItemId, String budgetItemCode, String budgetItemName, BigDecimal amount) {}

    /**
     * Junta mais um documento a uma fatura que já existe: a foto tirada na obra
     * e o PDF que o fornecedor mandou depois são o mesmo documento fiscal.
     *
     * O QR do ficheiro novo <b>preenche o que está vazio</b> e apenas
     * <b>avisa</b> quando diverge do que já lá está — nunca sobrepõe uma
     * correção feita à mão.
     */
    public InvoiceUploadResultDTO addDocument(UUID invoiceId, MultipartFile file) {
        ConstructionInvoice invoice = getById(invoiceId);

        validateFile(file);
        byte[] original = readBytes(file);
        String mime = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");
        String checksum = sha256Hex(original);

        // Só o ficheiro é verificado: a identidade da fatura é a que já lá está.
        // Sem excluir esta fatura — o índice único da V24 é global e apanha
        // também o mesmo ficheiro juntado duas vezes à mesma fatura; sem este
        // cheque, isso saía como DB_003 depois de o ficheiro já estar no Storage.
        documentRepository.findByChecksum(checksum, null).stream()
                .findFirst()
                .ifPresent(document -> {
                    ConstructionInvoice other = document.getInvoice();
                    if (invoiceId.equals(other.getId())) {
                        throw new BusinessException(ErrorCode.INVOICE_DUPLICATE_FILE,
                                "Este ficheiro já está anexado a esta fatura");
                    }
                    throw new BusinessException(ErrorCode.INVOICE_DUPLICATE_FILE, String.format(
                            "Este ficheiro já foi carregado em %s (%s, %s)",
                            whereItIs(other), describe(other), dateOf(other)));
                });

        Optional<AtInvoiceQrService.AtInvoiceData> qr = qrService.read(original, mime);
        List<String> warnings = qr.map(data -> {
            List<String> divergences = qrDivergences(invoice, data);
            applyQrData(invoice, data);
            return divergences;
        }).orElse(List.of());

        StoredContent stored = compressIfReadable(original, mime, file.getOriginalFilename(), qr.isPresent());
        addDocument(invoice, invoice.getEnterpriseId(), stored, checksum, (long) original.length);
        ConstructionInvoice saved = repository.save(invoice);

        return new InvoiceUploadResultDTO(
                toResponseDTO(saved, true),
                qr.isPresent(),
                List.of(),
                warnings);
    }

    /**
     * O que o QR do ficheiro novo diz de diferente do que a fatura já tinha
     * preenchido. Não altera nada — quem decide é quem está a olhar.
     */
    private static List<String> qrDivergences(ConstructionInvoice invoice, AtInvoiceQrService.AtInvoiceData data) {
        List<String> divergences = new ArrayList<>();
        if (!isBlank(invoice.getSupplierNif()) && data.issuerNif() != null
                && !invoice.getSupplierNif().equals(data.issuerNif())) {
            divergences.add("O QR deste ficheiro traz o NIF " + data.issuerNif()
                    + ", mas a fatura tem " + invoice.getSupplierNif() + ".");
        }
        if (!isBlank(invoice.getInvoiceNumber()) && data.documentNumber() != null
                && !normalizeDocumentNumber(invoice.getInvoiceNumber())
                        .equals(normalizeDocumentNumber(data.documentNumber()))) {
            divergences.add("O QR deste ficheiro traz o número " + data.documentNumber()
                    + ", mas a fatura tem " + invoice.getInvoiceNumber() + ".");
        }
        if (invoice.getTotalAmount() != null && data.totalAmount() != null
                && invoice.getTotalAmount().compareTo(data.totalAmount()) != 0) {
            divergences.add("O QR deste ficheiro traz o total " + data.totalAmount()
                    + ", mas a fatura tem " + invoice.getTotalAmount() + ".");
        }
        return divergences;
    }

    /** O carregamento de ficheiro sem {@code scope} é o de sempre: uma obra. */
    private static ConstructionInvoice.Scope scopeOrProject(String value) {
        return isBlank(value) ? ConstructionInvoice.Scope.PROJECT : parseScope(value);
    }

    private static ConstructionInvoice.Scope parseScope(String value) {
        try {
            return ConstructionInvoice.Scope.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.INVOICE_SCOPE_UNKNOWN, "Âmbito desconhecido: " + value);
        }
    }

    /**
     * O par scope/obra é o mesmo que o check da V26 impõe na base de dados —
     * verificado aqui para o erro sair com uma mensagem em vez de uma violação
     * de constraint.
     */
    private Enterprise resolveEnterpriseFor(ConstructionInvoice.Scope scope, UUID enterpriseId) {
        if (scope == ConstructionInvoice.Scope.PROJECT) {
            if (enterpriseId == null) {
                throw new BusinessException(ErrorCode.INVOICE_SCOPE_REQUIRES_ENTERPRISE);
            }
            return enterpriseRepository.findById(enterpriseId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.INVOICE_ENTERPRISE_NOT_FOUND));
        }
        if (enterpriseId != null) {
            throw new BusinessException(ErrorCode.INVOICE_SCOPE_FORBIDS_ENTERPRISE);
        }
        return null;
    }

    private static ConstructionInvoice.DocumentStatus registerStatus(String value) {
        if (isBlank(value)) {
            return ConstructionInvoice.DocumentStatus.MISSING;
        }
        ConstructionInvoice.DocumentStatus status = parseDocumentStatus(value);
        // ARCHIVED quer dizer "o papel está cá"; sem ficheiro seria mentira.
        if (status == ConstructionInvoice.DocumentStatus.ARCHIVED) {
            throw new BusinessException(ErrorCode.INVOICE_STATUS_REQUIRES_NO_DOCUMENT);
        }
        return status;
    }

    /**
     * As listas que não são de obra nenhuma: a quarentena ("Por identificar") e
     * as despesas da empresa. Ordem por omissão (do controlador): data da fatura,
     * da mais recente para a mais antiga — também na quarentena, desde 2026-11-13.
     */
    @Transactional(readOnly = true)
    public Page<ConstructionInvoiceResponseDTO> searchByScope(ConstructionInvoice.Scope scope,
                                                              Boolean outstanding, String q,
                                                              LocalDate uploadedFrom, LocalDate uploadedTo,
                                                              Pageable pageable) {
        Page<ConstructionInvoice> page = repository.searchByScope(
                scope, outstanding, isBlank(q) ? null : q.trim(),
                uploadedFrom == null ? null : zone.startOfDay(uploadedFrom),
                uploadedTo == null ? null : zone.startOfNextDay(uploadedTo),
                isBlank(q) ? null : parseSearchAmount(q.trim()),
                undatedLast(pageable));

        List<UUID> ids = page.getContent().stream().map(ConstructionInvoice::getId).toList();
        Map<UUID, List<ConstructionExpense>> allocations = loadAllocations(ids);
        Map<UUID, List<ConstructionInvoiceDocument>> documents = loadDocuments(ids);
        Map<UUID, List<InvoicePaymentSummaryDTO>> payments = paymentService.paymentsForInvoices(ids, false);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);

        return page.map(invoice -> toResponseDTO(invoice,
                allocations.getOrDefault(invoice.getId(), List.of()),
                documents.getOrDefault(invoice.getId(), List.of()),
                payments.getOrDefault(invoice.getId(), List.of()),
                creditNotes.getOrDefault(invoice.getId(), List.of()),
                false));
    }

    /** Abaixo disto, e sem filtro nenhum, a pesquisa global devolveria meia base de dados a cada tecla. */
    static final int GLOBAL_SEARCH_MIN_LENGTH = 2;

    /**
     * A pesquisa global de faturas — "onde está aquela fatura?" sem saber em
     * que obra, ou se na empresa ou na quarentena. As mais recentes primeiro.
     * Com um filtro (obra, âmbito, fornecedor, pagamento) o texto é opcional;
     * sem filtro, abaixo de {@link #GLOBAL_SEARCH_MIN_LENGTH} não pesquisa.
     */
    @Transactional(readOnly = true)
    public List<InvoiceSearchResultDTO> searchEverywhere(GlobalInvoiceSearchFilter filter, int limit) {
        String text = isBlank(filter.q()) ? "" : filter.q().trim();
        boolean hasFilter = filter.hasFilter();
        if (!hasFilter && text.length() < GLOBAL_SEARCH_MIN_LENGTH) {
            return List.of();
        }
        List<ConstructionInvoice> found = findEverywhere(filter, text, PageRequest.of(0, limit));
        List<UUID> ids = found.stream().map(ConstructionInvoice::getId).toList();
        Map<UUID, List<InvoicePaymentSummaryDTO>> payments = ids.isEmpty()
                ? Map.of()
                : paymentService.paymentsForInvoices(ids, false);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);
        // O lote só vale a pena mostrar numa obra com mais de um: com um só, "Obra · Orçamento" é ruído.
        List<UUID> enterpriseIds = found.stream()
                .map(ConstructionInvoice::getEnterprise)
                .filter(java.util.Objects::nonNull)
                .map(Enterprise::getId)
                .distinct()
                .toList();
        Map<UUID, Long> liveBudgets = enterpriseIds.isEmpty()
                ? Map.of()
                : budgetRepository.findByEnterpriseIdInAndDeletedAtIsNullOrderBySortOrderAsc(enterpriseIds).stream()
                        .collect(java.util.stream.Collectors.groupingBy(
                                budget -> budget.getEnterprise().getId(), java.util.stream.Collectors.counting()));
        return found.stream()
                .map(invoice -> new InvoiceSearchResultDTO(
                        invoice.getId(),
                        invoice.getDocumentType().name(),
                        invoice.getScope().name(),
                        invoice.getEnterprise() == null ? null : invoice.getEnterprise().getId(),
                        invoice.getEnterprise() == null ? null : invoice.getEnterprise().getName(),
                        invoice.getBudget() != null && invoice.getEnterprise() != null
                                && liveBudgets.getOrDefault(invoice.getEnterprise().getId(), 0L) > 1
                                ? invoice.getBudget().getName()
                                : null,
                        invoice.getInvoiceNumber(),
                        invoice.getSupplierName(),
                        invoice.getSupplierNif(),
                        invoice.getInvoiceDate(),
                        invoice.getTotalAmount(),
                        paymentStatusOf(invoice,
                                creditNotes.getOrDefault(invoice.getId(), List.of()),
                                payments.getOrDefault(invoice.getId(), List.of()))))
                .toList();
    }

    /** A query da pesquisa global — a lista e o resumo de totais usam exatamente a mesma. */
    private List<ConstructionInvoice> findEverywhere(GlobalInvoiceSearchFilter filter, String text, Pageable pageable) {
        return repository.searchEverywhere(
                text.isEmpty() ? null : text,
                text.isEmpty() ? null : parseSearchAmount(text),
                filter.enterpriseId() != null,
                filter.enterpriseId() != null ? filter.enterpriseId() : new UUID(0L, 0L),
                filter.scope() == null ? null : filter.scope().name(),
                isBlank(filter.supplierNif()) ? null : filter.supplierNif().trim(),
                isBlank(filter.paymentStatus()) ? null : filter.paymentStatus().trim().toUpperCase(),
                pageable);
    }

    /**
     * Total, pago e a pagar da pesquisa global com os mesmos filtros — sobre
     * tudo o que a pesquisa apanha, não só as 20/50 que a lista mostra. Mesma
     * regra de entrada que {@link #searchEverywhere}: sem filtro e com texto
     * curto, devolve zeros. Mesma conta que o {@link #totalsSummary} da obra.
     */
    @Transactional(readOnly = true)
    public InvoiceTotalsSummaryDTO searchEverywhereTotals(GlobalInvoiceSearchFilter filter, LocalDate today) {
        String text = isBlank(filter.q()) ? "" : filter.q().trim();
        if (!filter.hasFilter() && text.length() < GLOBAL_SEARCH_MIN_LENGTH) {
            return summarizeTotals(List.of(), today);
        }
        return summarizeTotals(findEverywhere(filter, text, Pageable.unpaged()), today);
    }

    /** O estado de pagamento como o {@link #toResponseDTO} o calcula: pago vs. total − notas de crédito. */
    private static String paymentStatusOf(ConstructionInvoice invoice, List<ConstructionInvoice> creditNotes,
                                          List<InvoicePaymentSummaryDTO> payments) {
        BigDecimal creditNoteTotal = creditNotes.stream()
                .map(ConstructionInvoice::getTotalAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netAmount = invoice.getTotalAmount() == null
                ? null
                : invoice.getTotalAmount().subtract(creditNoteTotal);
        BigDecimal paidAmount = payments.stream()
                .map(InvoicePaymentSummaryDTO::amountOnThisInvoice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return PaymentService.deriveStatus(netAmount, paidAmount).name();
    }

    private static final Pattern AMOUNT_WITH_THOUSANDS = Pattern.compile("\\d{1,3}(\\.\\d{3})+(,\\d{1,2})?");
    private static final Pattern PLAIN_AMOUNT = Pattern.compile("\\d+([.,]\\d{1,2})?");

    /**
     * O texto da pesquisa lido como valor, à portuguesa ou não: "1 234,56 €",
     * "1.234,56", "1234,56" e "1234.56" dão todos 1234.56. Null quando não é um
     * valor — aí a pesquisa é só por texto.
     */
    static BigDecimal parseSearchAmount(String text) {
        String compact = text.replace("€", "").replaceAll("[\\s\\u00A0]", "");
        if (AMOUNT_WITH_THOUSANDS.matcher(compact).matches()) {
            return new BigDecimal(compact.replace(".", "").replace(',', '.'));
        }
        if (PLAIN_AMOUNT.matcher(compact).matches()) {
            return new BigDecimal(compact.replace(',', '.'));
        }
        return null;
    }

    /** Substitui o ficheiro de uma fatura já registada, relendo o QR e a miniatura. */
    public InvoiceUploadResultDTO replaceFile(UUID id, MultipartFile file) {
        ConstructionInvoice invoice = getById(id);

        validateFile(file);
        byte[] original = readBytes(file);
        String mime = Optional.ofNullable(file.getContentType()).orElse("application/octet-stream");

        // Substituir o ficheiro é largar todos os documentos e pôr um só no lugar.
        // Acrescentar sem apagar é o que faz POST /{id}/documents.
        deleteDocuments(invoice);
        String checksum = sha256Hex(original);

        Optional<AtInvoiceQrService.AtInvoiceData> qr = qrService.read(original, mime);
        // Só preenche o que está vazio: correções feitas à mão não são deitadas
        // fora por se ter substituído a digitalização.
        qr.ifPresent(data -> applyQrData(invoice, data));

        UUID enterpriseId = invoice.getEnterpriseId();
        rejectIfDuplicate(invoice, checksum);

        StoredContent stored = compressIfReadable(original, mime, file.getOriginalFilename(), qr.isPresent());
        ConstructionInvoice saved = repository.save(invoice);
        addDocument(saved, enterpriseId, stored, checksum, (long) original.length);

        return new InvoiceUploadResultDTO(
                toResponseDTO(saved, true),
                qr.isPresent(),
                List.of(),
                qr.map(AtInvoiceQrService.AtInvoiceData::warnings).orElse(List.of()));
    }

    /**
     * O que se lê na notificação. Sem QR legível não há fornecedor nem número, e
     * nesse caso é mais honesto dizê-lo do que mostrar uma linha vazia.
     */
    private String descreveFatura(ConstructionInvoice invoice) {
        String fornecedor = invoice.getSupplierName() != null ? invoice.getSupplierName()
                : invoice.getSupplierNif() != null ? "NIF " + invoice.getSupplierNif()
                : null;
        String numero = invoice.getInvoiceNumber();

        if (fornecedor == null && numero == null) {
            return "Sem dados lidos do QR — é preciso preencher à mão.";
        }
        if (numero == null) return fornecedor;
        if (fornecedor == null) return numero;
        return fornecedor + " · " + numero;
    }

    private record StoredContent(byte[] content, String mimeType, String filename) {}

    /**
     * Comprime para guardar — mas só quando o QR já foi lido com sucesso.
     * Sem QR legível o original fica intacto: é a melhor hipótese para
     * revisão manual ou para um {@link #rescan} futuro.
     */
    private StoredContent compressIfReadable(byte[] original, String mime, String originalFilename, boolean qrRead) {
        if (!qrRead) {
            return new StoredContent(original, mime, originalFilename);
        }
        return compressionService.compress(original, mime)
                .map(result -> new StoredContent(result.content(), result.mimeType(), toJpegName(originalFilename)))
                .orElseGet(() -> new StoredContent(original, mime, originalFilename));
    }

    /** O conteúdo passou a JPEG; a extensão tem de acompanhar. */
    private static String toJpegName(String name) {
        if (name == null) {
            return "fatura.jpg";
        }
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        return base + ".jpg";
    }

    /**
     * Relê o QR do documento já arquivado e repõe os campos fiscais.
     *
     * É o desfazer de uma correção manual errada. Ao contrário de
     * {@link #applyQrData}, aqui o QR <b>sobrepõe-se</b> ao que está gravado —
     * é exatamente isso que se está a pedir. O nome do fornecedor e as notas
     * ficam intactos: não vêm do QR, são escritos por gente.
     *
     * Não toca no ficheiro nem na miniatura; para trocar a digitalização é
     * {@link #replaceFile}.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public InvoiceUploadResultDTO rescan(UUID id) {
        ConstructionInvoice invoice = getById(id);

        ConstructionInvoiceDocument document = primaryDocument(invoice.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.INVOICE_FILE_UNAVAILABLE));
        byte[] content = downloadStoredDocument(document);
        String mime = Optional.ofNullable(document.getMimeType()).orElse("application/octet-stream");

        // Sem QR legível não há nada por onde repor. Recusar é melhor do que
        // apagar o que lá está e deixar a fatura pior do que estava.
        AtInvoiceQrService.AtInvoiceData data = qrService.read(content, mime)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVOICE_QR_UNREADABLE));

        invoice.setSupplierNif(data.issuerNif());
        invoice.setInvoiceNumber(data.documentNumber());
        invoice.setInvoiceAtcud(data.atcud());
        invoice.setInvoiceDate(data.invoiceDate());
        invoice.setTotalAmount(data.totalAmount());
        invoice.setTaxableAmount(data.taxableAmount());
        invoice.setTaxAmount(data.taxAmount());

        List<ConstructionExpense> allocations = findAllocations(invoice.getId());

        // Mesma regra do update(): um lançamento não pode ficar sem data ou
        // total. Acontece quando o QR traz esses campos ilegíveis (ver os
        // warnings de AtInvoiceQrService) — a transação reverte e a fatura fica
        // como estava.
        if (!allocations.isEmpty() && invoice.needsReview()) {
            throw new BusinessException(ErrorCode.INVOICE_INCOMPLETE);
        }

        ConstructionInvoice saved = repository.save(invoice);
        resyncAllocations(allocations, saved);

        return new InvoiceUploadResultDTO(
                toResponseDTO(saved, true),
                true,
                findDuplicates(saved.getInvoiceAtcud(), saved.getId()),
                data.warnings());
    }

    /** O ficheiro que está no Storage, de volta em memória para ser relido. */
    private byte[] downloadStoredDocument(ConstructionInvoiceDocument document) {
        if (document.getBucket() == null || isBlank(document.getStorageKey())) {
            throw new BusinessException(ErrorCode.INVOICE_FILE_UNAVAILABLE);
        }
        try {
            return storageService.download(document.getBucket(), document.getStorageKey());
        } catch (IOException e) {
            log.warn("Não foi possível obter o ficheiro do documento {}: {}", document.getId(), e.getMessage());
            throw new BusinessException(ErrorCode.INVOICE_FILE_UNAVAILABLE);
        }
    }

    /**
     * O documento que representa a fatura quando é preciso um só: o mais antigo,
     * que é o que foi carregado no registo. É o que a lista mostra e o que o
     * {@link #rescan} relê.
     */
    private Optional<ConstructionInvoiceDocument> primaryDocument(UUID invoiceId) {
        return documentRepository.findFirstByInvoiceIdOrderByUploadedAtAsc(invoiceId);
    }

    /**
     * Preenche a partir do QR apenas os campos ainda vazios — nunca sobrepõe o
     * que alguém corrigiu à mão.
     */
    private void applyQrData(ConstructionInvoice invoice, AtInvoiceQrService.AtInvoiceData data) {
        if (isBlank(invoice.getSupplierNif()))   invoice.setSupplierNif(data.issuerNif());
        if (isBlank(invoice.getInvoiceNumber())) invoice.setInvoiceNumber(data.documentNumber());
        if (isBlank(invoice.getInvoiceAtcud()))  invoice.setInvoiceAtcud(data.atcud());
        if (invoice.getInvoiceDate() == null)    invoice.setInvoiceDate(data.invoiceDate());
        if (invoice.getTotalAmount() == null)    invoice.setTotalAmount(data.totalAmount());
        if (invoice.getTaxableAmount() == null)  invoice.setTaxableAmount(data.taxableAmount());
        if (invoice.getTaxAmount() == null)      invoice.setTaxAmount(data.taxAmount());

        applyKnownSupplierName(invoice);
    }

    /**
     * O QR da AT identifica o emitente <b>só pelo NIF</b> — não existe campo
     * para o nome. Se esse NIF já estiver no catálogo, a fatura nasce logo com
     * o nome da empresa em vez de ficar anónima à espera de alguém o escrever.
     *
     * Ver {@link Supplier} e {@link SupplierService}.
     */
    private void applyKnownSupplierName(ConstructionInvoice invoice) {
        if (!isBlank(invoice.getSupplierName()) || isBlank(invoice.getSupplierNif())) {
            return;
        }
        supplierRepository.findByNif(invoice.getSupplierNif().trim())
                .ifPresent(supplier -> invoice.setSupplierName(supplier.getName()));
    }

    /**
     * O nome a mostrar para o fornecedor: o da fatura e, se esta não o tiver, o
     * do catálogo para o mesmo NIF. Só leitura — não grava nada na fatura.
     *
     * Existe porque nem todas as faturas passam por {@link #applyKnownSupplierName}
     * (as que já existiam quando o NIF entrou no catálogo, notas de crédito,
     * quarentena…), e ver "500000000" numa sugestão quando a empresa está
     * registada ao lado é o que o utilizador apontou a 2026-09-17.
     */
    private String displaySupplierName(ConstructionInvoice invoice) {
        return displaySupplierName(invoice, catalogSupplierOf(invoice));
    }

    private String displaySupplierName(ConstructionInvoice invoice, Supplier catalogSupplier) {
        if (!isBlank(invoice.getSupplierName())) {
            return invoice.getSupplierName();
        }
        return catalogSupplier == null ? null : catalogSupplier.getName();
    }

    /** O fornecedor do catálogo com o NIF desta fatura, ou null. */
    private Supplier catalogSupplierOf(ConstructionInvoice invoice) {
        if (isBlank(invoice.getSupplierNif())) {
            return null;
        }
        return supplierRepository.findByNif(invoice.getSupplierNif().trim()).orElse(null);
    }

    // ── leitura ───────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ConstructionInvoice getById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.constructionInvoice(id.toString()));
    }

    @Transactional(readOnly = true)
    public ConstructionInvoiceResponseDTO getDetail(UUID id) {
        return toResponseDTO(getById(id), true);
    }

    /**
     * A caixa de entrada. O cliente abre-a com {@code allocated = false}, que é
     * o que interessa no dia-a-dia: o que entrou e ainda não foi classificado.
     */
    @Transactional(readOnly = true)
    public Page<ConstructionInvoiceResponseDTO> search(UUID enterpriseId, InvoiceSearchFilter filter, Pageable pageable) {
        Page<ConstructionInvoice> page = runSearch(enterpriseId, filter, pageable);

        // Uma query para as afetações da página toda, em vez de uma por linha.
        List<UUID> ids = page.getContent().stream().map(ConstructionInvoice::getId).toList();
        Map<UUID, List<ConstructionExpense>> allocations = loadAllocations(ids);
        Map<UUID, List<ConstructionInvoiceDocument>> documents = loadDocuments(ids);
        Map<UUID, List<InvoicePaymentSummaryDTO>> payments = paymentService.paymentsForInvoices(ids, false);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);

        return page.map(invoice -> toResponseDTO(invoice,
                allocations.getOrDefault(invoice.getId(), List.of()),
                documents.getOrDefault(invoice.getId(), List.of()),
                payments.getOrDefault(invoice.getId(), List.of()),
                creditNotes.getOrDefault(invoice.getId(), List.of()),
                false));
    }

    /**
     * O que ainda falta pagar nas faturas por liquidar de uma obra, com os
     * mesmos filtros da lista — para o número bater com o que está no ecrã.
     *
     * Reutiliza a query da lista sem paginação em vez de uma query de soma
     * própria: a definição de "por liquidar" (pago + NC &lt; total) já vive lá,
     * e uma segunda cópia em JPQL divergia à primeira mudança. São dezenas de
     * faturas, não milhares.
     */
    @Transactional(readOnly = true)
    public OutstandingInvoicesSummaryDTO outstandingSummary(UUID enterpriseId, InvoiceSearchFilter filter) {
        return summarizeOutstanding(runSearch(enterpriseId, filter.onlyOutstanding(), Pageable.unpaged()).getContent());
    }

    /**
     * A query da lista com o filtro desdobrado. A rubrica pedida vira a lista de
     * ids da sua sub-árvore — "tudo o que foi para a 4.2" inclui a 4.2.1 e a
     * 4.2.2, senão uma fatura repartida ao detalhe escapava ao filtro do capítulo.
     */
    private Page<ConstructionInvoice> runSearch(UUID enterpriseId, InvoiceSearchFilter f, Pageable pageable) {
        List<UUID> budgetItemIds = f.budgetItemId() == null ? List.of() : subtreeIds(enterpriseId, f.budgetItemId());
        boolean budgetFilter = f.budgetItemId() != null;
        return repository.search(
                enterpriseId, f.allocated(), f.needsReview(), f.outstanding(), f.sentToAccountant(), f.atChapter(),
                BudgetRowKind.ITEM, f.from(), f.to(), isBlank(f.q()) ? null : f.q().trim(),
                isBlank(f.supplierNif()) ? null : f.supplierNif().trim(),
                isBlank(f.documentType()) ? null : f.documentType().trim().toUpperCase(),
                isBlank(f.documentStatus()) ? null : f.documentStatus().trim().toUpperCase(),
                f.minAmount(), f.maxAmount(),
                isBlank(f.paymentStatus()) ? null : f.paymentStatus().trim().toUpperCase(),
                isBlank(f.allocationStatus()) ? null : f.allocationStatus().trim().toUpperCase(),
                budgetFilter,
                // Uma rubrica que não existe filtra tudo, de propósito — não pode
                // cair no "sem filtro" e devolver a lista inteira. O UUID de
                // enchimento é para o `in` nunca ficar vazio.
                budgetItemIds.isEmpty() ? List.of(new UUID(0L, 0L)) : budgetItemIds,
                f.budgetIds() != null && !f.budgetIds().isEmpty(),
                f.budgetIds() == null || f.budgetIds().isEmpty() ? List.of(new UUID(0L, 0L)) : f.budgetIds(),
                // O valor exato, como na pesquisa global: "1 234,56 €" encontra a fatura desse total.
                isBlank(f.q()) ? null : parseSearchAmount(f.q().trim()),
                undatedLast(pageable));
    }

    /**
     * Faturas sem data vão para o fim, nos dois sentidos: o Postgres põe os
     * {@code NULL} à frente num {@code desc}, e a lista abria com as faturas por
     * rever em vez das mais recentes. Igual ao {@code nulls last} das queries fixas.
     */
    static Pageable undatedLast(Pageable pageable) {
        if (pageable.getSort().getOrderFor("invoiceDate") == null) {
            return pageable;
        }
        Sort sort = Sort.by(pageable.getSort().stream()
                .map(order -> "invoiceDate".equals(order.getProperty()) ? order.nullsLast() : order)
                .toList());
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    /** A rubrica e tudo o que está por baixo dela (vivas), na obra dada; vazio se não for desta obra. */
    private List<UUID> subtreeIds(UUID enterpriseId, UUID budgetItemId) {
        Map<UUID, List<UUID>> childrenByParent = new HashMap<>();
        boolean found = false;
        for (ConstructionBudgetItem item : budgetItemRepository.findTreeByEnterpriseId(enterpriseId)) {
            if (item.isDeleted()) {
                continue;
            }
            if (item.getId().equals(budgetItemId)) {
                found = true;
            }
            if (item.getParent() != null) {
                childrenByParent.computeIfAbsent(item.getParent().getId(), k -> new ArrayList<>()).add(item.getId());
            }
        }
        if (!found) {
            return List.of();
        }
        List<UUID> out = new ArrayList<>();
        Deque<UUID> pending = new ArrayDeque<>(List.of(budgetItemId));
        while (!pending.isEmpty()) {
            UUID id = pending.pop();
            out.add(id);
            pending.addAll(childrenByParent.getOrDefault(id, List.of()));
        }
        return out;
    }

    /** O mesmo para a quarentena e as despesas da empresa. */
    @Transactional(readOnly = true)
    public OutstandingInvoicesSummaryDTO outstandingSummaryByScope(ConstructionInvoice.Scope scope, String q,
                                                                   LocalDate uploadedFrom, LocalDate uploadedTo) {
        List<ConstructionInvoice> outstanding = repository.searchByScope(
                scope, true, isBlank(q) ? null : q.trim(),
                uploadedFrom == null ? null : zone.startOfDay(uploadedFrom),
                uploadedTo == null ? null : zone.startOfNextDay(uploadedTo),
                isBlank(q) ? null : parseSearchAmount(q.trim()),
                Pageable.unpaged()).getContent();
        return summarizeOutstanding(outstanding);
    }

    /**
     * As faturas por liquidar de todas as obras e da empresa, por ordem de
     * urgência: vencidas primeiro, depois as que vencem mais cedo, e as sem
     * vencimento no fim. A quarentena fica de fora — não se paga o que ainda não
     * se sabe de quem é.
     *
     * Ordena e pagina em memória porque o vencimento é derivado (prazo do
     * fornecedor ou escrito à mão) e não há coluna por onde a base de dados o
     * ordene. Só a página pedida passa por {@link #toResponseDTO}, que é a parte
     * cara (miniaturas assinadas).
     *
     * Os filtros aplicam-se a seguir à ordenação e antes dos totais e da
     * paginação: os números do topo são do filtrado, e a ordem de urgência fica.
     */
    @Transactional(readOnly = true)
    public OutstandingByUrgencyDTO outstandingByUrgency(OutstandingFilter filter, int page, int size, LocalDate today) {
        List<ConstructionInvoice> outstanding =
                repository.findOutstandingExcludingScope(ConstructionInvoice.Scope.UNIDENTIFIED);

        Map<String, Supplier> suppliersByNif = supplierRepository.findAll().stream()
                .collect(Collectors.toMap(Supplier::getNif, Function.identity(), (first, second) -> first));
        Map<UUID, LocalDate> dueDates = new HashMap<>();
        for (ConstructionInvoice invoice : outstanding) {
            Supplier supplier = isBlank(invoice.getSupplierNif())
                    ? null
                    : suppliersByNif.get(invoice.getSupplierNif().trim());
            dueDates.put(invoice.getId(), InvoiceDueDate.of(invoice, supplier).dueDate());
        }

        // Desempate pela data da fatura: entre duas sem vencimento, a mais
        // antiga é a que está à espera há mais tempo.
        List<ConstructionInvoice> ordered = outstanding.stream()
                .sorted(Comparator
                        .comparing((ConstructionInvoice invoice) -> dueDates.get(invoice.getId()),
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ConstructionInvoice::getInvoiceDate,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(ConstructionInvoice::getId))
                .filter(invoice -> matchesOutstandingFilter(invoice, dueDates.get(invoice.getId()), filter, today))
                .toList();
        ordered = applyAdvancedOutstandingFilter(ordered, filter);

        // As opções do filtro de fornecedor saem daqui, antes de filtrar por ele:
        // só quem tem alguma coisa por liquidar (dentro dos outros filtros), e
        // escolher um fornecedor não esvazia a própria lista.
        List<OutstandingSupplierDTO> suppliers = outstandingSuppliers(ordered, suppliersByNif);
        if (!isBlank(filter.supplierNif())) {
            String nif = filter.supplierNif().trim();
            ordered = ordered.stream()
                    .filter(invoice -> invoice.getSupplierNif() != null && nif.equals(invoice.getSupplierNif().trim()))
                    .toList();
        }

        List<ConstructionInvoice> overdue = ordered.stream()
                .filter(invoice -> {
                    LocalDate dueDate = dueDates.get(invoice.getId());
                    return dueDate != null && dueDate.isBefore(today);
                })
                .toList();
        long withoutDueDate = ordered.stream()
                .filter(invoice -> dueDates.get(invoice.getId()) == null)
                .count();

        int safePage = Math.max(page, 0);
        int from = Math.min(safePage * size, ordered.size());
        List<ConstructionInvoice> slice = ordered.subList(from, Math.min(from + size, ordered.size()));

        List<UUID> ids = slice.stream().map(ConstructionInvoice::getId).toList();
        Map<UUID, List<ConstructionExpense>> allocations = loadAllocations(ids);
        Map<UUID, List<ConstructionInvoiceDocument>> documents = loadDocuments(ids);
        Map<UUID, List<InvoicePaymentSummaryDTO>> payments = paymentService.paymentsForInvoices(ids, false);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);

        Map<UUID, String> enterpriseNames = new LinkedHashMap<>();
        for (ConstructionInvoice invoice : slice) {
            if (invoice.getEnterprise() != null) {
                enterpriseNames.put(invoice.getEnterprise().getId(), invoice.getEnterprise().getName());
            }
        }

        return new OutstandingByUrgencyDTO(
                slice.stream()
                        .map(invoice -> toResponseDTO(invoice,
                                allocations.getOrDefault(invoice.getId(), List.of()),
                                documents.getOrDefault(invoice.getId(), List.of()),
                                payments.getOrDefault(invoice.getId(), List.of()),
                                creditNotes.getOrDefault(invoice.getId(), List.of()),
                                false))
                        .toList(),
                enterpriseNames,
                safePage,
                size,
                ordered.size(),
                summarizeOutstanding(ordered).total(),
                overdue.size(),
                summarizeOutstanding(overdue).total(),
                withoutDueDate,
                suppliers);
    }

    /**
     * Os fornecedores (por NIF) das faturas dadas, por nome. O nome é o do
     * catálogo; sem ficha, o que vem na fatura; sem nenhum, só o NIF. As
     * faturas sem NIF não dão opção — não há por onde filtrar.
     */
    private static List<OutstandingSupplierDTO> outstandingSuppliers(List<ConstructionInvoice> invoices,
                                                                     Map<String, Supplier> suppliersByNif) {
        Map<String, String> namesByNif = new HashMap<>();
        for (ConstructionInvoice invoice : invoices) {
            if (isBlank(invoice.getSupplierNif())) {
                continue;
            }
            String nif = invoice.getSupplierNif().trim();
            Supplier catalog = suppliersByNif.get(nif);
            String name = catalog != null && !isBlank(catalog.getName()) ? catalog.getName() : invoice.getSupplierName();
            // Não `merge`: o HashMap.merge rebenta com valor null, e um NIF sem nome nem ficha
            // deitava abaixo "A pagar" inteira (NPE, verificado a 2026-11-17). Fica o primeiro nome.
            if (namesByNif.get(nif) == null) {
                namesByNif.put(nif, isBlank(name) ? null : name);
            }
        }
        return namesByNif.entrySet().stream()
                .map(entry -> new OutstandingSupplierDTO(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing((OutstandingSupplierDTO s) -> s.name() == null ? s.nif() : s.name(),
                        String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /** Todos os filtros menos o de fornecedor, que o chamador aplica à parte. */
    /**
     * A pesquisa avançada de "A pagar" (2026-11-13): os mesmos campos do modal da
     * lista da obra, com a semântica do {@code ConstructionInvoiceRepository.search},
     * mas em memória — a lista já está carregada e ordenada por urgência, e são
     * dezenas de faturas. Pagamentos, repartições e documentos só se carregam se
     * o filtro que os precisa estiver ligado.
     */
    private List<ConstructionInvoice> applyAdvancedOutstandingFilter(List<ConstructionInvoice> invoices,
                                                                     OutstandingFilter f) {
        if (!f.hasAdvanced() || invoices.isEmpty()) {
            return invoices;
        }
        List<UUID> ids = invoices.stream().map(ConstructionInvoice::getId).toList();
        String q = isBlank(f.q()) ? null : f.q().trim().toLowerCase();

        Map<UUID, List<InvoicePaymentSummaryDTO>> payments =
                f.paymentStatus() != null ? paymentService.paymentsForInvoices(ids, false) : Map.of();
        Map<UUID, List<ConstructionExpense>> allocations =
                f.allocationStatus() != null || f.budgetItemId() != null ? loadAllocations(ids) : Map.of();
        Map<UUID, List<ConstructionInvoiceDocument>> documents = q != null ? loadDocuments(ids) : Map.of();
        Set<UUID> budgetItemIds = f.budgetItemId() == null
                ? Set.of()
                : new HashSet<>(subtreeIds(f.enterpriseId(), f.budgetItemId()));

        return invoices.stream().filter(invoice -> {
            if (q != null && !matchesText(invoice, documents.getOrDefault(invoice.getId(), List.of()), q)) {
                return false;
            }
            if (f.documentStatus() != null && (invoice.getDocumentStatus() == null
                    || !f.documentStatus().equals(invoice.getDocumentStatus().name()))) {
                return false;
            }
            BigDecimal total = invoice.getTotalAmount();
            if (f.minAmount() != null && (total == null || total.compareTo(f.minAmount()) < 0)) {
                return false;
            }
            if (f.maxAmount() != null && (total == null || total.compareTo(f.maxAmount()) > 0)) {
                return false;
            }
            LocalDate date = invoice.getInvoiceDate();
            if (f.from() != null && (date == null || date.isBefore(f.from()))) {
                return false;
            }
            if (f.to() != null && (date == null || date.isAfter(f.to()))) {
                return false;
            }
            if (f.paymentStatus() != null) {
                BigDecimal paid = payments.getOrDefault(invoice.getId(), List.of()).stream()
                        .map(InvoicePaymentSummaryDTO::amountOnThisInvoice)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                // Tudo aqui está por liquidar: "PAID" nunca casa; "PARTIAL" pede um total.
                boolean matches = switch (f.paymentStatus()) {
                    case "UNPAID" -> paid.signum() == 0;
                    case "PARTIAL" -> paid.signum() > 0 && total != null;
                    default -> false;
                };
                if (!matches) {
                    return false;
                }
            }
            List<ConstructionExpense> lines = allocations.getOrDefault(invoice.getId(), List.of());
            if (f.allocationStatus() != null) {
                BigDecimal allocated = lines.stream()
                        .map(ConstructionExpense::getTotalPrice)
                        .filter(java.util.Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal unallocated = total == null ? BigDecimal.ZERO : total.subtract(allocated);
                if (!f.allocationStatus().equals(allocationStatus(invoice, lines, unallocated))) {
                    return false;
                }
            }
            return f.budgetItemId() == null || lines.stream().anyMatch(line ->
                    line.getBudgetItem() != null && budgetItemIds.contains(line.getBudgetItem().getId()));
        }).toList();
    }

    /** Os mesmos campos do texto do {@code ConstructionInvoiceRepository.search}. */
    private static boolean matchesText(ConstructionInvoice invoice, List<ConstructionInvoiceDocument> documents,
                                       String q) {
        return containsIgnoreCase(invoice.getSupplierName(), q)
                || containsIgnoreCase(invoice.getSupplierNif(), q)
                || containsIgnoreCase(invoice.getInvoiceNumber(), q)
                || containsIgnoreCase(invoice.getInvoiceAtcud(), q)
                || containsIgnoreCase(invoice.getNotes(), q)
                || documents.stream().anyMatch(d -> containsIgnoreCase(d.getOriginalFilename(), q));
    }

    private static boolean containsIgnoreCase(String value, String lowerQuery) {
        return value != null && value.toLowerCase().contains(lowerQuery);
    }

    private static boolean matchesOutstandingFilter(ConstructionInvoice invoice, LocalDate dueDate,
                                                    OutstandingFilter filter, LocalDate today) {
        if (filter.enterpriseId() != null
                && (invoice.getEnterprise() == null || !filter.enterpriseId().equals(invoice.getEnterprise().getId()))) {
            return false;
        }
        if (filter.company() && invoice.getScope() != ConstructionInvoice.Scope.COMPANY) {
            return false;
        }
        if (filter.dueBucket() != null && !filter.dueBucket().matches(dueDate, today)) {
            return false;
        }
        if (filter.approvedForPayment() != null && filter.approvedForPayment() != invoice.isApprovedForPayment()) {
            return false;
        }
        return filter.sentToAccountant() == null || filter.sentToAccountant() == invoice.isSentToAccountant();
    }

    private OutstandingInvoicesSummaryDTO summarizeOutstanding(List<ConstructionInvoice> invoices) {
        List<UUID> ids = invoices.stream().map(ConstructionInvoice::getId).toList();
        Map<UUID, List<InvoicePaymentSummaryDTO>> payments = paymentService.paymentsForInvoices(ids, false);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);

        BigDecimal total = BigDecimal.ZERO;
        long withoutTotal = 0;
        for (ConstructionInvoice invoice : invoices) {
            if (invoice.getTotalAmount() == null) {
                withoutTotal++;
                continue;
            }
            // Líquido − pago, a mesma conta do `toResponseDTO`.
            BigDecimal creditNoteTotal = creditNotes.getOrDefault(invoice.getId(), List.of()).stream()
                    .map(ConstructionInvoice::getTotalAmount)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal paid = payments.getOrDefault(invoice.getId(), List.of()).stream()
                    .map(InvoicePaymentSummaryDTO::amountOnThisInvoice)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal remaining = invoice.getTotalAmount().subtract(creditNoteTotal).subtract(paid);
            if (remaining.signum() > 0) {
                total = total.add(remaining);
            }
        }
        return new OutstandingInvoicesSummaryDTO(invoices.size(), total, withoutTotal);
    }

    /**
     * Total, pago e a pagar das faturas da obra com os mesmos filtros da lista
     * (incluindo {@code outstanding}) — o resumo do filtro por fornecedor. Mesma
     * conta do {@link #summarizeOutstanding}: líquido = total − NC, e liquidada
     * quando líquido − pago ≤ 0 (inclui as anuladas por NC).
     */
    @Transactional(readOnly = true)
    public InvoiceTotalsSummaryDTO totalsSummary(UUID enterpriseId, InvoiceSearchFilter filter, LocalDate today) {
        return summarizeTotals(runSearch(enterpriseId, filter, Pageable.unpaged()).getContent(), today);
    }

    /**
     * A conta do {@link #totalsSummary}, partilhada com a pesquisa global. As NC saem (descontam na origem).
     * O "vencido" usa o mesmo {@link InvoiceDueDate} que o {@link #outstandingByUrgency}, mas só conta as
     * que têm total: é a parte do "A pagar" que já passou o prazo.
     */
    private InvoiceTotalsSummaryDTO summarizeTotals(List<ConstructionInvoice> found, LocalDate today) {
        List<ConstructionInvoice> invoices = found.stream()
                .filter(i -> i.getDocumentType() != ConstructionInvoice.DocumentType.CREDIT_NOTE)
                .toList();
        if (invoices.isEmpty()) {
            return new InvoiceTotalsSummaryDTO(0, BigDecimal.ZERO, 0, BigDecimal.ZERO, 0, BigDecimal.ZERO, 0,
                    0, BigDecimal.ZERO);
        }
        Map<String, Supplier> suppliersByNif = supplierRepository.findAll().stream()
                .collect(Collectors.toMap(Supplier::getNif, Function.identity(), (first, second) -> first));
        List<UUID> ids = invoices.stream().map(ConstructionInvoice::getId).toList();
        // Só a soma por fatura, numa query agrupada: o `paymentsForInvoices` monta o detalhe de cada
        // pagamento (carregando-os um a um) e com 281 faturas levava 12 s (verificado a 2026-11-17).
        Map<UUID, BigDecimal> paidByInvoice = paymentService.paidSums(ids);
        Map<UUID, List<ConstructionInvoice>> creditNotes = loadCreditNotes(ids);

        BigDecimal total = BigDecimal.ZERO;
        BigDecimal paidTotal = BigDecimal.ZERO;
        BigDecimal outstanding = BigDecimal.ZERO;
        long paidCount = 0;
        long outstandingCount = 0;
        long withoutTotal = 0;
        BigDecimal overdue = BigDecimal.ZERO;
        long overdueCount = 0;
        for (ConstructionInvoice invoice : invoices) {
            BigDecimal paid = paidByInvoice.getOrDefault(invoice.getId(), BigDecimal.ZERO);
            paidTotal = paidTotal.add(paid);
            if (invoice.getTotalAmount() == null) {
                withoutTotal++;
                outstandingCount++;
                continue;
            }
            BigDecimal creditNoteTotal = creditNotes.getOrDefault(invoice.getId(), List.of()).stream()
                    .map(ConstructionInvoice::getTotalAmount)
                    .filter(java.util.Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal net = invoice.getTotalAmount().subtract(creditNoteTotal);
            total = total.add(net);
            // Liquidada = líquido − pago ≤ 0 — a definição do filtro `outstanding`
            // e do `deriveStatus` (inclui as anuladas por inteiro por NC).
            BigDecimal remaining = net.subtract(paid);
            if (remaining.signum() > 0) {
                outstandingCount++;
                outstanding = outstanding.add(remaining);
                Supplier supplier = isBlank(invoice.getSupplierNif())
                        ? null
                        : suppliersByNif.get(invoice.getSupplierNif().trim());
                LocalDate dueDate = InvoiceDueDate.of(invoice, supplier).dueDate();
                if (dueDate != null && dueDate.isBefore(today)) {
                    overdueCount++;
                    overdue = overdue.add(remaining);
                }
            } else {
                paidCount++;
            }
        }
        return new InvoiceTotalsSummaryDTO(invoices.size(), total, paidCount, paidTotal,
                outstandingCount, outstanding, withoutTotal, overdueCount, overdue);
    }

    /**
     * O que está por classificar: quantas e quanto. O "Gasto" do orçamento só
     * conta o que já está numa rubrica; isto é a outra metade do total faturado.
     */
    @Transactional(readOnly = true)
    public PendingInvoicesSummaryDTO pendingSummary(UUID enterpriseId, UUID budgetId) {
        boolean lotFilter = budgetId != null;
        UUID lotId = lotFilter ? budgetId : new UUID(0L, 0L);
        return new PendingInvoicesSummaryDTO(repository.countPending(enterpriseId, lotFilter, lotId),
                repository.sumPending(enterpriseId, lotFilter, lotId));
    }

    /**
     * Rubrica onde as faturas deste fornecedor costumam ser lançadas neste
     * projeto. É o que transforma a associação num clique a partir da segunda
     * fatura do mesmo fornecedor.
     *
     * @return vazio quando ainda não há histórico, ou quando a rubrica sugerida
     *         entretanto desapareceu
     */
    @Transactional(readOnly = true)
    public Optional<ConstructionBudgetItem> suggestBudgetItem(UUID enterpriseId, String supplierNif) {
        if (isBlank(supplierNif)) {
            return Optional.empty();
        }
        return repository
                .findBudgetItemIdsUsedBySupplier(enterpriseId, supplierNif.trim(), PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .flatMap(budgetItemRepository::findById)
                .filter(item -> !item.isDeleted());
    }

    /**
     * A rubrica que esta fatura provavelmente merece, com a origem declarada.
     *
     * Dois níveis, e o primeiro que existir ganha:
     *
     * <ol>
     *   <li><b>histórico nesta obra</b> — a rubrica onde as faturas deste NIF
     *       costumam ser lançadas aqui. É "a mais usada", não "a última", de
     *       propósito: uma classificação errada isolada não passa a mandar na
     *       sugestão, corrige-se sozinha à medida que as certas se acumulam;</li>
     *   <li><b>histórico noutra obra, por código</b> — na primeira fatura de um
     *       fornecedor nesta obra não há nada acima; se ele foi lançado no
     *       {@code 4.2.1} de outra obra e esta também tem um {@code 4.2.1}, vale
     *       como palpite. Orçamentos de empreiteiros diferentes não partilham a
     *       numeração e aí simplesmente não há sugestão.</li>
     * </ol>
     *
     * Não há nível de regras declaradas: ficaram de fora da fase 4 (2026-09-08).
     *
     * @return vazio quando não há histórico, quando a fatura não é de obra, ou
     *         quando a rubrica sugerida entretanto desapareceu
     */
    @Transactional(readOnly = true)
    public Optional<RubricSuggestionDTO> suggestRubric(UUID invoiceId) {
        ConstructionInvoice invoice = getById(invoiceId);
        UUID enterpriseId = invoice.getEnterpriseId();
        String nif = invoice.getSupplierNif();

        if (enterpriseId == null || isBlank(nif)) {
            return Optional.empty();
        }
        String supplierNif = nif.trim();

        Optional<RubricSuggestionDTO> fromThisProject =
                repository.findRubricUsesBySupplier(enterpriseId, supplierNif, PageRequest.of(0, 1))
                        .stream()
                        .findFirst()
                        .flatMap(use -> budgetItemRepository.findById(use.getBudgetItemId())
                                .map(item -> new RubricSuggestionDTO(
                                        item.getId(), item.getCode(), item.getName(),
                                        "HISTORY_PROJECT",
                                        historyProjectExplanation(invoice, item, use),
                                        null)));
        if (fromThisProject.isPresent()) {
            return fromThisProject;
        }

        return repository.findRubricCodesUsedElsewhere(enterpriseId, supplierNif, PageRequest.of(0, 3))
                .stream()
                // A obra-alvo pode não ter o código; nesse caso passa-se ao
                // seguinte em vez de desistir — daí pedir 3 e não 1. Numa obra com
                // vários lotes o código pode existir em mais do que um: aí não se
                // adivinha o lote, passa-se também ao seguinte.
                .flatMap(use -> budgetItemRepository
                        .findUniqueByEnterpriseIdAndCode(enterpriseId, use.getCode())
                        .filter(item -> item.getRowKind().acceptsExpenses())
                        .map(item -> new RubricSuggestionDTO(
                                item.getId(), item.getCode(), item.getName(),
                                "HISTORY_GLOBAL",
                                historyGlobalExplanation(invoice, item, use),
                                use.getEnterpriseName()))
                        .stream())
                .findFirst();
    }

    private String historyProjectExplanation(ConstructionInvoice invoice, ConstructionBudgetItem item,
                                             ConstructionInvoiceRepository.SupplierRubricUse use) {
        String supplier = firstNonBlank(displaySupplierName(invoice), invoice.getSupplierNif(), "este fornecedor");
        String rubric = firstNonBlank(item.getCode(), item.getName());
        return use.getTotalUses() == use.getUses()
                ? "Todas as faturas de %s nesta obra foram para %s.".formatted(supplier, rubric)
                : "%d das %d faturas de %s nesta obra foram para %s."
                        .formatted(use.getUses(), use.getTotalUses(), supplier, rubric);
    }

    private String historyGlobalExplanation(ConstructionInvoice invoice, ConstructionBudgetItem item,
                                            ConstructionInvoiceRepository.SupplierRubricCodeUse use) {
        String supplier = firstNonBlank(displaySupplierName(invoice), invoice.getSupplierNif(), "este fornecedor");
        return "Primeira fatura de %s nesta obra. Em %s foi lançada em %s, e esta obra também tem essa rubrica."
                .formatted(supplier, firstNonBlank(use.getEnterpriseName(), "outra obra"), item.getCode());
    }

    // ── edição ────────────────────────────────────────────────

    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionInvoice update(UUID id, ConstructionInvoiceUpsertDTO dto) {
        ConstructionInvoice invoice = getById(id);

        // Guardado antes de escrever por cima: a verificação de duplicado só
        // corre se a identidade do documento mudar de facto.
        String previousAtcud = invoice.getInvoiceAtcud();
        String previousNif = invoice.getSupplierNif();
        String previousNumber = invoice.getInvoiceNumber();

        // A base tributável e o total de impostos não aparecem aqui de propósito:
        // são o que o QR da AT declarou, não campos de edição — ver
        // ConstructionInvoiceUpsertDTO. Corrigir o total à mão não os recalcula,
        // porque o que lá está é o que a AT recebeu.
        invoice.setSupplierName(trimToNull(dto.supplierName()));
        invoice.setSupplierNif(trimToNull(dto.supplierNif()));
        invoice.setInvoiceNumber(trimToNull(dto.invoiceNumber()));
        invoice.setInvoiceAtcud(trimToNull(dto.invoiceAtcud()));
        invoice.setInvoiceDate(dto.invoiceDate());
        invoice.setTotalAmount(dto.totalAmount());
        invoice.setNotes(trimToNull(dto.notes()));
        invoice.setDescription(trimToNull(dto.description()));
        invoice.setPossibleEnterprises(trimToNull(dto.possibleEnterprises()));
        invoice.setAskWhom(trimToNull(dto.askWhom()));
        // Null não é "limpar": o estado do papel também é mexido por quem junta
        // ou larga um documento, e um PUT que o omita não pode desfazer isso.
        if (!isBlank(dto.documentStatus())) {
            invoice.setDocumentStatus(parseDocumentStatus(dto.documentStatus()));
        }

        // Agora — e não antes — é que os campos são os corrigidos. Este é o
        // único momento em que uma fatura sem QR legível ganha identidade: até
        // aqui não havia ATCUD nem número por onde a comparar, e por isso ela
        // entrou sem passar por verificação nenhuma. Sem isto, completar duas
        // fotos da mesma fatura à mão criava dois lançamentos iguais.
        //
        // Só quando a identidade muda: de outro modo, um duplicado que já
        // esteja na base — carregado antes de isto existir — passava a
        // bloquear qualquer edição, incluindo mexer só nas notas. Quem não
        // toca no número não pode ser travado por uma colisão que já lá estava.
        boolean identityChanged =
                !Objects.equals(previousAtcud, invoice.getInvoiceAtcud())
                        || !Objects.equals(previousNif, invoice.getSupplierNif())
                        || !Objects.equals(previousNumber, invoice.getInvoiceNumber());
        if (identityChanged) {
            // Editar campos não traz ficheiro novo: só as chaves de identidade
            // (ATCUD e NIF+número) são reverificadas, o checksum não se aplica.
            rejectIfDuplicate(invoice, null);
        }

        List<ConstructionExpense> allocations = findAllocations(invoice.getId());

        // Apagar a data ou o total de uma fatura já lançada deixaria o
        // lançamento sem os campos que a despesa exige. Vale mais recusar aqui,
        // com uma mensagem que se percebe, do que rebentar na constraint.
        if (!allocations.isEmpty() && invoice.needsReview()) {
            throw new BusinessException(ErrorCode.INVOICE_INCOMPLETE);
        }

        ConstructionInvoice saved = repository.save(invoice);

        // As despesas que nasceram desta fatura têm de acompanhar a correção,
        // senão o orçamento continua a somar o valor errado.
        resyncAllocations(allocations, saved);

        return saved;
    }

    /** Só a nota — a edição rápida da lista, sem passar pelo PUT que substitui a fatura inteira. */
    public ConstructionInvoice setNotes(UUID id, String notes) {
        ConstructionInvoice invoice = getById(id);
        invoice.setNotes(trimToNull(notes));
        return repository.save(invoice);
    }

    /**
     * Escreve (ou apaga, com null) o vencimento manual da fatura. Sem ele o
     * vencimento é o calculado pelo prazo do fornecedor — ver {@link InvoiceDueDate}.
     */
    public ConstructionInvoice setDueDateOverride(UUID id, LocalDate dueDate) {
        ConstructionInvoice invoice = getById(id);
        if (dueDate != null && invoice.getDocumentType() == ConstructionInvoice.DocumentType.CREDIT_NOTE) {
            throw new BusinessException(ErrorCode.INVOICE_IS_CREDIT_NOTE);
        }
        invoice.setDueDateOverride(dueDate);
        return repository.save(invoice);
    }

    /**
     * Aprova (ou retira a aprovação de) uma fatura para pagamento.
     *
     * Só se aprova o que ainda há para pagar: uma nota de crédito não se paga,
     * e aprovar uma fatura já liquidada não decide nada. Retirar é sempre
     * possível, mesmo depois de paga — a aprovação não é o que valida o
     * pagamento, por isso tirá-la não o desfaz.
     */
    public ConstructionInvoice setApprovedForPayment(UUID id, boolean approved) {
        ConstructionInvoice invoice = getById(id);

        if (approved) {
            if (invoice.getDocumentType() == ConstructionInvoice.DocumentType.CREDIT_NOTE) {
                throw new BusinessException(ErrorCode.INVOICE_IS_CREDIT_NOTE);
            }
            BigDecimal net = paymentService.netAmount(invoice);
            if (PaymentService.deriveStatus(net, paymentService.paidAmount(id)) == PaymentStatus.PAID) {
                throw new BusinessException(ErrorCode.INVOICE_ALREADY_PAID);
            }
            // Aprovar outra vez não muda quem aprovou primeiro nem quando.
            if (!invoice.isApprovedForPayment()) {
                invoice.setApprovedForPayment(true);
                invoice.setApprovedForPaymentAt(OffsetDateTime.now());
                authContext.currentProfileId().ifPresent(invoice::setApprovedForPaymentBy);
                notifyAccountantsOfApproval(invoice);
            }
        } else {
            invoice.setApprovedForPayment(false);
            invoice.setApprovedForPaymentAt(null);
            invoice.setApprovedForPaymentBy(null);
        }

        return repository.save(invoice);
    }

    /**
     * Avisa a contabilidade de que há uma fatura nova para pagar. Só na passagem
     * de "por aprovar" a "aprovada" (aprovar outra vez não chega aqui), e nunca a
     * quem acabou de aprovar. As faturas de obras de teste não avisam: não
     * aparecem em "A pagar", e o aviso apontaria para nada.
     */
    private void notifyAccountantsOfApproval(ConstructionInvoice invoice) {
        if (invoice.getEnterprise() != null && Boolean.TRUE.equals(invoice.getEnterprise().getIsTest())) {
            return;
        }
        UUID approver = invoice.getApprovedForPaymentBy();
        List<UUID> recipients = profileRepository
                .findIdsByRoleInAndAccountStatus(List.of(ProfileRole.ACCOUNTANT), AccountStatus.unlocked)
                .stream()
                .filter(id -> !id.equals(approver))
                .toList();
        String dono = invoice.getEnterprise() == null ? "Empresa" : invoice.getEnterprise().getName();
        notifications.notifyAll(
                recipients,
                Notification.TYPE_INVOICE_APPROVED,
                "Fatura aprovada para pagamento",
                descreveFatura(invoice) + " · " + dono,
                "/backoffice/invoices/outstanding?approved=true",
                invoice.getId());
    }

    /** Marca (ou desmarca) a fatura como enviada para a contabilidade. */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionInvoice setSentToAccountant(UUID id, boolean sent) {
        ConstructionInvoice invoice = getById(id);

        invoice.setSentToAccountant(sent);
        if (sent) {
            invoice.setSentToAccountantAt(OffsetDateTime.now());
            authContext.currentProfileId().ifPresent(invoice::setSentToAccountantBy);
        } else {
            invoice.setSentToAccountantAt(null);
            invoice.setSentToAccountantBy(null);
        }

        return repository.save(invoice);
    }


    /**
     * Remove <b>um</b> documento da fatura — o ficheiro e a miniatura no Storage,
     * e a linha. A fatura fica; se este era o último documento, o estado do papel
     * volta a {@code MISSING}, porque {@code ARCHIVED} sem ficheiro seria mentira.
     *
     * <p>Distinto de {@code POST /{id}/file}, que substitui e larga todos.
     */
    public void deleteDocument(UUID invoiceId, UUID documentId) {
        ConstructionInvoice invoice = getById(invoiceId);
        ConstructionInvoiceDocument document = documentRepository
                .findByIdAndInvoiceId(documentId, invoiceId)
                .orElseThrow(() -> ResourceNotFoundException.invoiceDocument(documentId.toString()));

        deleteQuietly(document.getBucket(), document.getStorageKey());
        deleteQuietly(document.getBucket(), document.getThumbnailKey());
        documentRepository.delete(document);
        documentRepository.flush();

        if (documentRepository.countByInvoiceId(invoiceId) == 0) {
            invoice.setDocumentStatus(ConstructionInvoice.DocumentStatus.MISSING);
        }
    }
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public void delete(UUID id) {
        ConstructionInvoice invoice = getById(id);
        // Paga por uma folha de caixa: o pagamento era só desta fatura e sai com ela; a despesa da
        // folha fica, sem fatura (decisão de 2026-12-09, notes/roadmap/folha-de-caixa.md).
        cashSheetLineRepository.findByInvoiceId(id).ifPresent(line -> {
            UUID paymentId = line.getPaymentId();
            line.setInvoiceId(null);
            line.setPaymentId(null);
            cashSheetLineRepository.save(line);
            if (paymentId != null) {
                paymentService.deleteForCashSheet(paymentId);
            }
        });
        deleteDocuments(invoice);
        // A despesa vai atrás por FK cascade: um valor no orçamento sem
        // documento que o justifique não serviria a ninguém.
        repository.delete(invoice);
    }

    // ── afetação à rubrica ────────────────────────────────────

    /**
     * Liga a fatura a uma rubrica, criando o lançamento correspondente.
     *
     * É aqui — e só aqui — que a data e o total passam a ser obrigatórios: a
     * despesa exige ambos, e é dela que sai o gasto real da rubrica.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionExpense allocate(UUID invoiceId, UUID budgetItemId) {
        ConstructionInvoice invoice = getById(invoiceId);

        if (!findAllocations(invoiceId).isEmpty()) {
            throw new BusinessException(ErrorCode.INVOICE_ALREADY_ALLOCATED);
        }

        // Uma rubrica pertence sempre a uma obra: uma fatura da quarentena ou da
        // empresa não tem onde ser lançada enquanto não for identificada.
        if (invoice.getScope() != ConstructionInvoice.Scope.PROJECT) {
            throw new BusinessException(ErrorCode.INVOICE_SCOPE_NOT_ALLOCATABLE);
        }

        ConstructionBudgetItem item = requireItemOf(invoice, budgetItemId);
        bindLot(invoice, List.of(item));
        return expenseRepository.save(newAllocation(invoice, item, invoice.getTotalAmount()));
    }

    /**
     * Define o lote da fatura (ou o limpa) antes de a classificar, para a obra de
     * vários lotes. Recusa se a fatura já tem despesas: o lote de uma despesa é o
     * da sua rubrica, e trocá-lo à frente delas punha as duas coisas em desacordo.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionInvoice setBudget(UUID invoiceId, UUID budgetId) {
        ConstructionInvoice invoice = getById(invoiceId);
        if (Objects.equals(invoice.getBudgetId(), budgetId)) {
            return invoice;
        }
        List<ConstructionExpense> allocations = findAllocations(invoiceId);
        // Uma fatura classificada antes do lote existir só ganha o lote que as suas
        // rubricas já têm; trocá-lo ou limpá-lo com despesas lançadas recusa-se.
        boolean fixesLegacyLot = invoice.getBudgetId() == null && budgetId != null
                && allocations.stream().allMatch(expense -> budgetId.equals(expense.getBudgetItem().getBudgetId()));
        if (!allocations.isEmpty() && !fixesLegacyLot) {
            throw new BusinessException(ErrorCode.INVOICE_BUDGET_HAS_ALLOCATIONS);
        }
        if (budgetId == null) {
            invoice.setBudget(null);
            return repository.save(invoice);
        }
        if (invoice.getScope() != ConstructionInvoice.Scope.PROJECT) {
            throw new BusinessException(ErrorCode.INVOICE_SCOPE_NOT_ALLOCATABLE);
        }
        invoice.setBudget(liveLotOf(invoice.getEnterpriseId(), budgetId));
        return repository.save(invoice);
    }

    /**
     * Confirma que as rubricas são de um só lote e que esse é o da fatura, antes
     * de qualquer escrita. Numa obra de vários lotes a fatura tem de ter lote já
     * escolhido; numa obra de um só lote deduz-se o único que existe.
     */
    private void bindLot(ConstructionInvoice invoice, List<ConstructionBudgetItem> items) {
        UUID lotId = items.get(0).getBudgetId();
        if (items.stream().anyMatch(item -> !lotId.equals(item.getBudgetId()))) {
            throw new BusinessException(ErrorCode.INVOICE_BUDGET_OTHER_LOT);
        }
        if (invoice.getBudgetId() != null) {
            if (!lotId.equals(invoice.getBudgetId())) {
                throw new BusinessException(ErrorCode.INVOICE_BUDGET_OTHER_LOT);
            }
            return;
        }
        if (liveLotsOf(invoice.getEnterpriseId()).size() > 1) {
            throw new BusinessException(ErrorCode.INVOICE_BUDGET_REQUIRED);
        }
        invoice.setBudget(items.get(0).getBudget());
    }

    private List<ConstructionBudget> liveLotsOf(UUID enterpriseId) {
        return budgetRepository.findByEnterpriseIdOrderBySortOrderAscCreatedAtAsc(enterpriseId).stream()
                .filter(lot -> lot.getDeletedAt() == null)
                .toList();
    }

    private ConstructionBudget liveLotOf(UUID enterpriseId, UUID budgetId) {
        return liveLotsOf(enterpriseId).stream()
                .filter(lot -> lot.getId().equals(budgetId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_LOT_NOT_FOUND));
    }

    /**
     * Uma linha de afetação nova.
     *
     * O valor pode ser null — é o caso da fatura que foi pedida ao fornecedor e
     * ainda não chegou (§7): classifica-se na mesma e a despesa nasce a zero,
     * para a rubrica já saber que ela vem aí. O {@code allocationStatus} da
     * fatura fica {@code PROVISIONAL}, que é o que permite contá-las depois.
     */
    private ConstructionExpense newAllocation(ConstructionInvoice invoice,
                                              ConstructionBudgetItem item,
                                              BigDecimal amount) {
        ConstructionExpense expense = new ConstructionExpense();
        expense.setInvoice(invoice);
        expense.setBudgetItem(item);
        expense.setDescription(invoice.getNotes());
        authContext.currentProfileId().ifPresent(expense::setCreatedBy);
        syncExpenseLabels(expense, invoice);
        expense.setTotalPrice(amount == null ? BigDecimal.ZERO : amount);
        // Uma despesa exige data; sem QR legível ainda não há uma da fatura.
        if (expense.getExpenseDate() == null) {
            expense.setExpenseDate(LocalDate.now());
        }
        return expense;
    }

    /**
     * Reparte a fatura por N rubricas, substituindo a repartição que lá estiver.
     *
     * É o {@code allocate} sem o pressuposto de que uma folha pertence toda ao
     * mesmo sítio: a fatura do armazém que traz cimento e ferragens deixa de ter
     * de ir toda para uma rubrica só — que era o principal motivo para o gasto
     * por rubrica não bater certo com o Excel da Vilatro.
     *
     * A soma <b>é</b> imposta aqui, ao contrário da repartição de uma nota de
     * crédito: a NC corrige uma fatura que já pode estar torta e prender o
     * utilizador não ajudava, mas uma fatura repartida a menos deixa dinheiro
     * fora do orçamento sem ninguém dar por isso.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public List<ConstructionExpense> split(UUID invoiceId, List<InvoiceSplitLineDTO> lines) {
        ConstructionInvoice invoice = getById(invoiceId);

        if (lines == null || lines.isEmpty()) {
            throw new BusinessException(ErrorCode.INVOICE_SPLIT_EMPTY);
        }
        if (invoice.getScope() != ConstructionInvoice.Scope.PROJECT) {
            throw new BusinessException(ErrorCode.INVOICE_SCOPE_NOT_ALLOCATABLE);
        }
        if (lines.stream().map(InvoiceSplitLineDTO::budgetItemId).distinct().count() != lines.size()) {
            throw new BusinessException(ErrorCode.INVOICE_SPLIT_DUPLICATE_ITEM);
        }

        // Uma fatura ainda sem total classifica-se na mesma, com as linhas a
        // zero (§7) — é o que permite à rubrica saber que ela vem aí. Com total,
        // a repartição tem de o esgotar.
        boolean provisional = invoice.getTotalAmount() == null;
        if (!provisional) {
            BigDecimal sum = lines.stream()
                    .map(line -> line.amount() == null ? BigDecimal.ZERO : line.amount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (sum.compareTo(invoice.getTotalAmount()) != 0) {
                throw new BusinessException(ErrorCode.INVOICE_SPLIT_SUM_MISMATCH);
            }
        }

        List<ConstructionBudgetItem> items = lines.stream()
                .map(line -> requireItemOf(invoice, line.budgetItemId()))
                .toList();
        bindLot(invoice, items);
        List<ConstructionExpense> replacement = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            replacement.add(newAllocation(invoice, items.get(i),
                    provisional ? BigDecimal.ZERO : lines.get(i).amount()));
        }

        // Substituir, não acrescentar: a repartição antiga sai inteira, senão a
        // soma passava a contar duas vezes.
        expenseRepository.deleteAll(findAllocations(invoiceId));
        return expenseRepository.saveAll(replacement);
    }

    /**
     * Classifica várias faturas para a mesma rubrica, à melhor esforço.
     *
     * Uma falha não derruba as outras — é o mesmo princípio do carregamento de
     * ficheiros, que já é deliberadamente por-ficheiro. O caso real que isto
     * evita: das cinco faturas selecionadas, uma foi classificada há um minuto
     * noutro separador; tudo-ou-nada faria perder as outras quatro por causa
     * dela, e a pessoa não saberia qual foi.
     *
     * Apanhar a exceção aqui é seguro porque o {@code allocate} valida <b>antes</b>
     * de gravar seja o que for: nenhuma falha deixa a transação meio escrita.
     */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public BatchAllocateResultDTO batchAllocate(List<UUID> invoiceIds, UUID budgetItemId) {
        int succeeded = 0;
        List<BatchAllocateResultDTO.Failure> failures = new ArrayList<>();

        for (UUID invoiceId : invoiceIds) {
            try {
                allocate(invoiceId, budgetItemId);
                succeeded++;
            } catch (BusinessException e) {
                // Apanha também a ResourceNotFoundException, que dela deriva —
                // a fatura pode ter sido apagada entre a seleção e o envio.
                failures.add(failure(invoiceId, e.getErrorCode().getCode(), e.getMessage()));
            }
        }
        return new BatchAllocateResultDTO(succeeded, failures);
    }

    private BatchAllocateResultDTO.Failure failure(UUID invoiceId, String errorCode, String message) {
        String number = repository.findById(invoiceId)
                .map(ConstructionInvoice::getInvoiceNumber)
                .orElse(null);
        return new BatchAllocateResultDTO.Failure(invoiceId, number, errorCode, message);
    }

    /** A rubrica tem de existir, ser desta obra e aceitar despesas. */
    private ConstructionBudgetItem requireItemOf(ConstructionInvoice invoice, UUID budgetItemId) {
        ConstructionBudgetItem item = budgetItemRepository.findById(budgetItemId)
                .filter(candidate -> !candidate.isDeleted())
                .orElseThrow(() -> new BusinessException(ErrorCode.EXPENSE_BUDGET_ITEM_NOT_FOUND));
        if (!item.getEnterprise().getId().equals(invoice.getEnterpriseId())) {
            throw new BusinessException(ErrorCode.INVOICE_ITEM_OTHER_ENTERPRISE);
        }
        if (!item.getRowKind().acceptsExpenses()) {
            throw new BusinessException(ErrorCode.EXPENSE_ITEM_NOT_EXPENSABLE);
        }
        return item;
    }

    /** Desfaz a associação: apaga <b>todas</b> as linhas e devolve a fatura à caixa de entrada. */
    @CacheEvict(cacheNames = CacheConfig.BUDGET_TREE, allEntries = true)
    public ConstructionInvoice deallocate(UUID invoiceId) {
        ConstructionInvoice invoice = getById(invoiceId);
        List<ConstructionExpense> allocations = findAllocations(invoiceId);
        if (allocations.isEmpty()) {
            throw new BusinessException(ErrorCode.INVOICE_NOT_ALLOCATED);
        }

        expenseRepository.deleteAll(allocations);
        return invoice;
    }

    /**
     * Nome e valores do lançamento saem da fatura. O nome tenta o fornecedor, o
     * número do documento e por fim o ficheiro — a despesa tem de aparecer na
     * lista da rubrica com alguma coisa que se reconheça.
     *
     * Copia o total <b>inteiro</b> da fatura, por isso só serve o caso de uma
     * despesa. Numa fatura repartida, quem manda é {@link #resyncAllocations}.
     */
    private void syncExpenseFromInvoice(ConstructionExpense expense, ConstructionInvoice invoice) {
        syncExpenseLabels(expense, invoice);
        expense.setTotalPrice(invoice.getTotalAmount());
    }

    /** Só o que identifica a despesa; o valor fica de fora de propósito. */
    private void syncExpenseLabels(ConstructionExpense expense, ConstructionInvoice invoice) {
        expense.setName(firstNonBlank(
                invoice.getSupplierName(),
                invoice.getInvoiceNumber(),
                primaryDocument(invoice.getId()).map(ConstructionInvoiceDocument::getOriginalFilename).orElse(null),
                "Fatura"));
        expense.setExpenseDate(invoice.getInvoiceDate());
    }

    /**
     * Faz as despesas acompanharem uma correção da fatura.
     *
     * Com <b>uma</b> despesa, ela vale a fatura toda e o total copia-se — é o que
     * sempre se fez. Com a fatura <b>repartida</b>, copiar o total para cada
     * linha multiplicaria o gasto por N: as proporções foram escolhidas por
     * alguém e só essa pessoa as pode voltar a decidir, por isso aqui só se
     * atualiza o que identifica a despesa. Se o total mudou, a repartição fica
     * desalinhada de propósito — e é o {@code allocationStatus} que passa a
     * dizer {@code PARTIAL}, em vez de a app inventar uma divisão nova.
     */
    private void resyncAllocations(List<ConstructionExpense> allocations, ConstructionInvoice invoice) {
        if (allocations.size() == 1) {
            syncExpenseFromInvoice(allocations.get(0), invoice);
            return;
        }
        allocations.forEach(expense -> syncExpenseLabels(expense, invoice));
    }

    // ── DTOs ──────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public ConstructionInvoiceResponseDTO toResponseDTO(ConstructionInvoice invoice, boolean includeFileUrl) {
        return toResponseDTO(invoice,
                findAllocations(invoice.getId()),
                documentRepository.findByInvoiceIdOrderByUploadedAtAsc(invoice.getId()),
                paymentService.paymentsForInvoice(invoice.getId(), includeFileUrl),
                repository.findCreditNotesFor(invoice.getId()),
                includeFileUrl);
    }

    private ConstructionInvoiceResponseDTO toResponseDTO(ConstructionInvoice invoice,
                                                         List<ConstructionExpense> allocations,
                                                         List<ConstructionInvoiceDocument> documents,
                                                         List<InvoicePaymentSummaryDTO> payments,
                                                         List<ConstructionInvoice> creditNotes,
                                                         boolean includeFileUrl) {
        // Os campos singulares só se preenchem quando não há ambiguidade. Com a
        // fatura repartida ficam a null: quem precisa da verdade lê a lista.
        ConstructionExpense soleAllocation = allocations.size() == 1 ? allocations.get(0) : null;
        ConstructionBudgetItem item = soleAllocation == null ? null : soleAllocation.getBudgetItem();

        BigDecimal allocatedTotal = allocations.stream()
                .map(ConstructionExpense::getTotalPrice)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        // Numa nota de crédito as despesas são negativas por desenho, logo o que
        // se espera repartir é `−total`. Sem isto, uma NC de 100 repartida a
        // −100 dava `100 − (−100) = 200` por repartir e ficava `PARTIAL` para
        // sempre — o ecrã dizia "por repartir: 200,00 €" numa NC já completa.
        BigDecimal expectedAllocation = invoice.getTotalAmount() == null
                ? null
                : invoice.getDocumentType() == ConstructionInvoice.DocumentType.CREDIT_NOTE
                        ? invoice.getTotalAmount().negate()
                        : invoice.getTotalAmount();
        BigDecimal unallocatedAmount = expectedAllocation == null
                ? null
                : expectedAllocation.subtract(allocatedTotal);
        String allocationStatus = allocationStatus(invoice, allocations, unallocatedAmount);
        // Os campos soltos de ficheiro descrevem o documento principal e são o
        // que a UI ainda lê hoje; a lista completa vem em `documents`. Uma fatura
        // sem documento nenhum é legal desde a V24 e traz tudo isto a null.
        ConstructionInvoiceDocument primary = documents.isEmpty() ? null : documents.get(0);

        // Líquido = total − Σ notas de crédito. É o que os pagamentos cobrem e o
        // que a comparação orçamento vs. gasto usa.
        BigDecimal creditNoteTotal = creditNotes.stream()
                .map(ConstructionInvoice::getTotalAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netAmount = invoice.getTotalAmount() == null
                ? null
                : invoice.getTotalAmount().subtract(creditNoteTotal);

        // Estado de pagamento é derivado: soma das ligações vs. líquido da fatura.
        BigDecimal paidAmount = payments.stream()
                .map(InvoicePaymentSummaryDTO::amountOnThisInvoice)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String paymentStatus = PaymentService.deriveStatus(netAmount, paidAmount).name();

        Supplier catalogSupplier = catalogSupplierOf(invoice);
        InvoiceDueDate due = InvoiceDueDate.of(invoice, catalogSupplier);

        return new ConstructionInvoiceResponseDTO(
                invoice.getId(),
                invoice.getEnterpriseId(),
                invoice.getBudgetId(),
                invoice.getScope().name(),
                invoice.getDocumentType().name(),
                invoice.getRelatedInvoiceId(),
                invoice.getDocumentStatus().name(),
                invoice.getDescription(),

                displaySupplierName(invoice, catalogSupplier),
                invoice.getSupplierNif(),
                catalogSupplier == null ? List.of() : List.copyOf(catalogSupplier.getIbans()),
                invoice.getInvoiceNumber(),
                invoice.getInvoiceAtcud(),
                invoice.getInvoiceDate(),
                invoice.getTotalAmount(),
                invoice.getTaxableAmount(),
                invoice.getTaxAmount(),
                invoice.getNotes(),
                due.dueDate(),
                invoice.getDueDateOverride(),
                due.basis().name(),
                invoice.getPossibleEnterprises(),
                invoice.getAskWhom(),
                invoice.needsReview(),

                !allocations.isEmpty(),
                soleAllocation == null ? null : soleAllocation.getId(),
                item == null ? null : item.getId(),
                item == null ? null : item.getCode(),
                item == null ? null : item.getName(),
                allocations.stream().map(this::toAllocationDTO).toList(),
                allocationStatus,
                unallocatedAmount,

                includeFileUrl && primary != null
                        ? signedUrls.resolve(primary.getBucket(), primary.getStorageKey()) : null,
                primary == null ? null : signedUrls.resolve(primary.getBucket(), primary.getThumbnailKey()),
                primary == null ? null : primary.getOriginalFilename(),
                primary == null ? null : primary.getMimeType(),
                primary == null ? null : primary.getSizeBytes(),
                primary == null ? null : primary.getOriginalSizeBytes(),
                primary == null ? null : primary.getUploadedBy(),
                primary == null ? null : resolveProfileName(primary.getUploadedBy()),
                primary == null ? null : primary.getUploadedAt(),
                documents.stream().map(document -> toDocumentDTO(document, includeFileUrl)).toList(),

                paymentStatus,
                paidAmount,
                netAmount,
                payments,

                creditNoteTotal,
                creditNotes.stream().map(this::toCreditNoteRef).toList(),

                // Histórico de transferências: só no detalhe (mesma condição do fileUrl).
                includeFileUrl ? loadTransfers(invoice.getId()) : List.of(),

                // Recibos: só no detalhe, como as transferências (assinam o URL do ficheiro).
                includeFileUrl ? supplierReceiptService.receiptsForInvoice(invoice.getId()) : List.of(),

                invoice.isSentToAccountant(),
                invoice.getSentToAccountantBy(),
                resolveProfileName(invoice.getSentToAccountantBy()),
                resolveProfileRole(invoice.getSentToAccountantBy()),
                invoice.getSentToAccountantAt(),

                invoice.isApprovedForPayment(),
                invoice.getApprovedForPaymentBy(),
                resolveProfileName(invoice.getApprovedForPaymentBy()),
                invoice.getApprovedForPaymentAt(),

                invoice.getCreatedBy(),
                resolveProfileName(invoice.getCreatedBy()),
                invoice.getCreatedAt(),
                invoice.getUpdatedAt());
    }

    private InvoiceDocumentDTO toDocumentDTO(ConstructionInvoiceDocument document, boolean includeFileUrl) {
        return new InvoiceDocumentDTO(
                document.getId(),
                includeFileUrl ? signedUrls.resolve(document.getBucket(), document.getStorageKey()) : null,
                signedUrls.resolve(document.getBucket(), document.getThumbnailKey()),
                document.getOriginalFilename(),
                document.getMimeType(),
                document.getSizeBytes(),
                document.getOriginalSizeBytes(),
                document.getKind().name(),
                document.getPageNumber(),
                document.getUploadedBy(),
                resolveProfileName(document.getUploadedBy()),
                document.getUploadedAt());
    }

    private CreditNoteRefDTO toCreditNoteRef(ConstructionInvoice creditNote) {
        return new CreditNoteRefDTO(
                creditNote.getId(),
                creditNote.getInvoiceNumber(),
                creditNote.getInvoiceDate(),
                creditNote.getTotalAmount(),
                creditNote.getDocumentStatus().name());
    }

    // ── auxiliares ────────────────────────────────────────────

    /** As rubricas por onde esta fatura está repartida. Vazio = por classificar. */
    private List<ConstructionExpense> findAllocations(UUID invoiceId) {
        return expenseRepository.findByInvoiceIdOrderByCreatedAtAsc(invoiceId);
    }

    private InvoiceAllocationDTO toAllocationDTO(ConstructionExpense expense) {
        ConstructionBudgetItem item = expense.getBudgetItem();
        return new InvoiceAllocationDTO(
                expense.getId(),
                item == null ? null : item.getId(),
                item == null ? null : item.getCode(),
                item == null ? null : item.getName(),
                expense.getTotalPrice(),
                isChapter(item));
    }

    /**
     * Mesma regra do ecrã "Classificar" ({@code BudgetItemSearchResultDTO}): uma
     * rubrica é "ao capítulo" quando ainda tem pelo menos uma filha {@code ITEM}
     * — a despesa devia ter ido para a filha, não para aqui.
     */
    private boolean isChapter(ConstructionBudgetItem item) {
        return item != null && budgetItemRepository.existsByParentIdAndRowKind(item.getId(), BudgetRowKind.ITEM);
    }

    /**
     * Quanto da fatura já está posto em rubricas.
     *
     * {@code PROVISIONAL} é o caso do §7: uma fatura que ainda não tem total (foi
     * pedida ao fornecedor e não chegou) pode na mesma ser classificada, e as
     * despesas nascem a zero. Não é "incompleta" — é o que se sabe hoje, e tem de
     * se distinguir de uma fatura com total por repartir, senão a comparação
     * orçamento vs. gasto não consegue avisar quantas destas existem.
     */
    private String allocationStatus(ConstructionInvoice invoice,
                                    List<ConstructionExpense> allocations,
                                    BigDecimal unallocatedAmount) {
        if (allocations.isEmpty()) {
            return "NONE";
        }
        if (invoice.getTotalAmount() == null) {
            return "PROVISIONAL";
        }
        return unallocatedAmount.signum() == 0 ? "COMPLETE" : "PARTIAL";
    }

    /** As notas de crédito de uma página inteira de faturas numa query. */
    private Map<UUID, List<ConstructionInvoice>> loadCreditNotes(List<UUID> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return Map.of();
        }
        return repository.findCreditNotesForAll(invoiceIds).stream()
                .collect(Collectors.groupingBy(ConstructionInvoice::getRelatedInvoiceId));
    }

    /** Os documentos de uma página inteira de faturas numa query, em vez de uma por linha. */
    private Map<UUID, List<ConstructionInvoiceDocument>> loadDocuments(List<UUID> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return Map.of();
        }
        return documentRepository.findByInvoiceIdInOrderByUploadedAtAsc(invoiceIds).stream()
                .collect(Collectors.groupingBy(document -> document.getInvoice().getId()));
    }

    /**
     * As afetações de uma página inteira de faturas numa query.
     *
     * Era um {@code Map<UUID, ConstructionExpense>} construído com
     * {@code toMap(..., (a, b) -> a)} — que **deitava fora em silêncio** a
     * segunda despesa de uma fatura. Não se notava enquanto o
     * {@code uq_expense_invoice} garantia que ela não existia; a {@code V32}
     * largou-o, e a partir daí uma fatura repartida aparecia na lista como se
     * estivesse só na primeira rubrica.
     */
    private Map<UUID, List<ConstructionExpense>> loadAllocations(List<UUID> invoiceIds) {
        if (invoiceIds.isEmpty()) {
            return Map.of();
        }
        return expenseRepository.findByInvoiceIdIn(invoiceIds).stream()
                .collect(Collectors.groupingBy(e -> e.getInvoice().getId()));
    }

    /**
     * Recusa se a fatura colidir com outra do mesmo projeto.
     *
     * Três chaves, verificadas por ordem de certeza — a mais forte primeiro:
     *
     * <ul>
     *   <li><b>checksum</b> — o ficheiro, byte a byte. Não depende do QR nem de
     *       nada escrito à mão, por isso é a única que apanha duas cópias do
     *       mesmo ficheiro quando nenhuma tem QR legível (ver notes/bugs.md,
     *       caso 3).</li>
     *   <li><b>ATCUD</b> — o identificador que a AT atribui ao documento. Vem do
     *       QR, e é o que apanha o mesmo papel fotografado outra vez — bytes
     *       diferentes, mesmo documento.</li>
     *   <li><b>(NIF do fornecedor, número do documento)</b> — a chave de negócio.
     *       É esta que apanha o duplicado quando o QR falhou e alguém completou
     *       os campos à mão: nesse momento o ATCUD continua vazio e a chave
     *       anterior não serve de nada. O mesmo fornecedor não emite dois
     *       documentos com o mesmo número — mas o número é escrito à mão dos
     *       dois lados, e cada software de faturação formata-o à sua maneira
     *       ("FT 2024/123", "FT2024-123", …). Por isso a comparação é feita
     *       normalizada ({@link #normalizeDocumentNumber}), não por igualdade
     *       exata.</li>
     * </ul>
     *
     * Sem nenhuma das três não há como comparar, e a fatura segue para revisão
     * manual como sempre.
     */
    private void rejectIfDuplicate(ConstructionInvoice invoice, String checksum) {
        // No carregamento a fatura ainda não tem id; a query trata o null.
        UUID excludeId = invoice.getId();

        // O checksum é a única das três chaves que já é global (V24): o mesmo
        // ficheiro não entra duas vezes em obra nenhuma. Por isso a mensagem tem
        // de dizer onde está o primeiro, que pode nem ser deste projeto.
        if (!isBlank(checksum)) {
            documentRepository.findByChecksum(checksum, excludeId).stream()
                    .findFirst()
                    .ifPresent(document -> {
                        ConstructionInvoice other = document.getInvoice();
                        throw new BusinessException(ErrorCode.INVOICE_DUPLICATE_FILE, String.format(
                                "Este ficheiro já foi carregado em %s (%s, %s)",
                                whereItIs(other), describe(other), dateOf(other)));
                    });
        }

        if (!isBlank(invoice.getInvoiceAtcud())) {
            repository.findByAtcud(invoice.getInvoiceAtcud(), excludeId).stream()
                    .findFirst()
                    .ifPresent(other -> {
                        throw new BusinessException(ErrorCode.INVOICE_DUPLICATE_ATCUD, String.format(
                                "Já existe uma fatura com este ATCUD em %s (%s, %s)",
                                whereItIs(other), describe(other), dateOf(other)));
                    });
        }

        if (!isBlank(invoice.getSupplierNif()) && !isBlank(invoice.getInvoiceNumber())) {
            String normalizedNumber = normalizeDocumentNumber(invoice.getInvoiceNumber());
            repository.findBySupplierNif(invoice.getSupplierNif(), excludeId)
                    .stream()
                    .filter(other -> normalizedNumber.equals(normalizeDocumentNumber(other.getInvoiceNumber())))
                    .findFirst()
                    .ifPresent(other -> {
                        throw new BusinessException(ErrorCode.INVOICE_DUPLICATE_DOCUMENT, String.format(
                                "Já existe uma fatura deste fornecedor com o número %s em %s (%s, %s)",
                                invoice.getInvoiceNumber(), whereItIs(other), describe(other), dateOf(other)));
                    });
        }
    }

    /**
     * Onde está a fatura com que se colidiu. Só o nome do projeto por agora — a
     * quarentena e as despesas da empresa entram aqui quando o {@code scope}
     * existir (V26).
     */
    private static String whereItIs(ConstructionInvoice invoice) {
        Enterprise enterprise = invoice.getEnterprise();
        if (enterprise != null) {
            return enterprise.getName();
        }
        return invoice.getScope() == ConstructionInvoice.Scope.COMPANY
                ? "despesas da empresa"
                : "faturas por identificar";
    }

    /** Algo que identifique a outra fatura na mensagem, mesmo sem QR lido. */
    private static String describe(ConstructionInvoice invoice) {
        return firstNonBlank(invoice.getSupplierName(), invoice.getInvoiceNumber(), "sem fornecedor");
    }

    private static String dateOf(ConstructionInvoice invoice) {
        return invoice.getInvoiceDate() != null ? invoice.getInvoiceDate().toString() : "sem data";
    }

    private List<DuplicateInvoiceRefDTO> findDuplicates(String atcud, UUID excludeId) {
        if (isBlank(atcud)) {
            return List.of();
        }
        List<ConstructionInvoice> found = repository.findByAtcud(atcud, excludeId);
        Map<UUID, List<ConstructionExpense>> allocations = loadAllocations(
                found.stream().map(ConstructionInvoice::getId).toList());

        return found.stream()
                .map(other -> {
                    // O aviso de duplicado identifica a outra fatura por uma
                    // rubrica. Repartida, não há "a" rubrica — a primeira chega
                    // para a reconhecer, e o detalhe mostra a repartição toda.
                    List<ConstructionExpense> expenses =
                            allocations.getOrDefault(other.getId(), List.of());
                    ConstructionBudgetItem item = expenses.isEmpty()
                            ? null : expenses.get(0).getBudgetItem();
                    return new DuplicateInvoiceRefDTO(
                            other.getId(),
                            other.getSupplierName(),
                            other.getInvoiceNumber(),
                            other.getInvoiceDate(),
                            other.getTotalAmount(),
                            item == null ? null : item.getCode(),
                            item == null ? null : item.getName());
                })
                .toList();
    }

    /**
     * A chave assenta no projeto e num UUID novo, não no id da fatura: assim o
     * ficheiro sobe antes do {@code save}, e uma única gravação chega. Também
     * mantém as faturas do mesmo projeto juntas no bucket, que é como se olha
     * para elas quando é preciso ir lá ver à mão.
     */
    private ConstructionInvoiceDocument addDocument(ConstructionInvoice invoice, UUID enterpriseId,
                                                    StoredContent stored, String checksum,
                                                    Long originalSizeBytes) {
        ConstructionInvoiceDocument document = new ConstructionInvoiceDocument();
        document.setInvoice(invoice);
        document.setChecksumSha256(checksum);
        document.setOriginalSizeBytes(originalSizeBytes);

        // Sem obra (despesas da empresa, quarentena) a pasta é o âmbito.
        String folder = enterpriseId != null ? enterpriseId.toString() : invoice.getScope().name().toLowerCase();
        storeDocument(document, folder, stored.filename(), stored.content(), stored.mimeType());
        storeThumbnail(document, folder, stored.content(), stored.mimeType());

        // Ter papel é o que faz o estado ARCHIVED. "Pedir" e "imprimir" deixam
        // de fazer sentido a partir do momento em que o documento chega.
        invoice.setDocumentStatus(ConstructionInvoice.DocumentStatus.ARCHIVED);
        return documentRepository.save(document);
    }

    private void storeDocument(ConstructionInvoiceDocument document, String folder,
                               String originalFilename, byte[] content, String mime) {
        String safeName = storageService.sanitizeFileName(originalFilename);
        String key = String.format("construction-invoices/%s/%s_%s",
                folder, UUID.randomUUID().toString().substring(0, 8), safeName);

        try (InputStream in = new ByteArrayInputStream(content)) {
            storageService.upload(BUCKET, key, mime, in);
        } catch (IOException e) {
            throw StorageException.uploadError(originalFilename, e);
        }

        document.setBucket(BUCKET);
        document.setStorageKey(key);
        document.setOriginalFilename(originalFilename);
        document.setMimeType(mime);
        // O tamanho é o do que realmente foi para o Storage — `content` pode já
        // vir comprimido por InvoiceCompressionService, diferente do upload recebido.
        document.setSizeBytes((long) content.length);
        document.setUploadedAt(OffsetDateTime.now());
        authContext.currentProfileId().ifPresent(document::setUploadedBy);
    }

    /**
     * A miniatura é um extra. Falhar aqui não pode custar a fatura, que já está
     * carregada e é o que interessa — a lista cai num ícone de ficheiro.
     */
    private void storeThumbnail(ConstructionInvoiceDocument document, String folder, byte[] content, String mime) {
        Optional<byte[]> thumbnail = thumbnailService.render(content, mime);
        if (thumbnail.isEmpty()) {
            document.setThumbnailKey(null);
            document.setThumbnailMime(null);
            return;
        }

        String key = String.format("construction-invoices/%s/thumb_%s.jpg",
                folder, UUID.randomUUID().toString().substring(0, 8));
        try (InputStream in = new ByteArrayInputStream(thumbnail.get())) {
            storageService.upload(BUCKET, key, InvoiceThumbnailService.THUMBNAIL_MIME, in);
            document.setThumbnailKey(key);
            document.setThumbnailMime(InvoiceThumbnailService.THUMBNAIL_MIME);
        } catch (IOException e) {
            log.warn("Não foi possível guardar a miniatura da fatura: {}", e.getMessage());
            document.setThumbnailKey(null);
            document.setThumbnailMime(null);
        }
    }

    /**
     * Larga todos os documentos da fatura — os ficheiros no Storage e as linhas.
     * A fatura em si fica: sem documento é um estado legal desde a V24.
     */
    private void deleteDocuments(ConstructionInvoice invoice) {
        List<ConstructionInvoiceDocument> documents =
                documentRepository.findByInvoiceIdOrderByUploadedAtAsc(invoice.getId());
        documents.forEach(document -> {
            deleteQuietly(document.getBucket(), document.getStorageKey());
            deleteQuietly(document.getBucket(), document.getThumbnailKey());
        });
        documentRepository.deleteAll(documents);
        invoice.setDocumentStatus(ConstructionInvoice.DocumentStatus.MISSING);
    }

    /** O estado do papel vem do cliente como texto; um valor que não exista é erro de pedido. */
    private static ConstructionInvoice.DocumentStatus parseDocumentStatus(String value) {
        try {
            return ConstructionInvoice.DocumentStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "Estado de documento desconhecido: " + value);
        }
    }

    private void deleteQuietly(String bucket, String key) {
        if (bucket == null || isBlank(key)) {
            return;
        }
        try {
            storageService.delete(bucket, key);
        } catch (IOException e) {
            log.warn("Não foi possível eliminar {}/{} do storage: {}", bucket, key, e.getMessage());
        }
    }

    /** SHA-256 do conteúdo, em hexadecimal minúsculo — a chave de duplicado mais forte que há. */
    private static String sha256Hex(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 é garantido pela JVM (java.security.MessageDigestSpi
            // standard algorithm names) — nunca acontece na prática.
            throw new IllegalStateException("SHA-256 indisponível na JVM", e);
        }
    }

    private byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw StorageException.uploadError(file.getOriginalFilename(), e);
        }
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw FileUploadException.empty(file != null ? file.getOriginalFilename() : "fatura");
        }

        String mime = Optional.ofNullable(file.getContentType()).orElse("");
        if (!INVOICE_MIME.contains(mime)) {
            throw FileUploadException.invalidType(file.getOriginalFilename(), mime, "PDF, JPEG, PNG");
        }

        if (file.getSize() > MAX_INVOICE_BYTES) {
            throw FileUploadException.sizeExceeded(file.getOriginalFilename(), file.getSize(), MAX_INVOICE_BYTES);
        }
    }

    private String resolveProfileName(UUID profileId) {
        if (profileId == null) {
            return null;
        }
        return profileRepository.findById(profileId).map(Profile::getName).orElse(null);
    }

    private String resolveProfileRole(UUID profileId) {
        if (profileId == null) {
            return null;
        }
        return profileRepository.findById(profileId)
                .map(profile -> profile.getRole() == null ? null : profile.getRole().name())
                .orElse(null);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (!isBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    /** Ver {@link DocumentNumbers#normalize} — partilhado com os recibos. */
    private static String normalizeDocumentNumber(String value) {
        return DocumentNumbers.normalize(value);
    }
}
