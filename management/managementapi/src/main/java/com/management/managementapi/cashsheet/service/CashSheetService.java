package com.management.managementapi.cashsheet.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.management.managementapi.cashsheet.dto.CashSheetCreateRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetDetailDTO;
import com.management.managementapi.cashsheet.dto.CashSheetInvoiceCandidateDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLineDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLineRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLinkInvoiceRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetPatchRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetRecentInvoiceDTO;
import com.management.managementapi.cashsheet.dto.CashSheetSummaryDTO;
import com.management.managementapi.cashsheet.dto.CashSheetTopUpDTO;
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
import com.management.managementapi.enterprises.model.ConstructionInvoice;
import com.management.managementapi.enterprises.model.Payment;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.repository.ConstructionBudgetRepository;
import com.management.managementapi.enterprises.repository.ConstructionInvoiceRepository;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.enterprises.service.PaymentService;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.exeption.ResourceNotFoundException;
import com.management.managementapi.model.Profile;
import com.management.managementapi.model.enums.AccountStatus;
import com.management.managementapi.model.enums.ProfileRole;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.security.AuthContext;
import com.management.managementapi.service.attendance.AttendanceZone;

/**
 * A folha de caixa do gestor de obra (notes/roadmap/folha-de-caixa.md, fase 2).
 *
 * <p>Invariantes: no máximo uma folha aberta por gestor; numeração por gestor e ano; o transporte
 * de uma folha é o saldo gravado ao fechar a anterior (só a primeira o edita); despesas e entradas
 * só numa folha aberta; só a última folha se reabre.
 */
@Service
@Transactional
public class CashSheetService {

    private final CashSheetRepository sheets;
    private final CashSheetLineRepository lines;
    private final CashSheetTopUpRepository topUps;
    private final ProfileRepository profiles;
    private final EnterpriseRepository enterprises;
    private final ConstructionBudgetRepository budgets;
    private final AuthContext authContext;
    private final AttendanceZone zone;
    private final ConstructionInvoiceRepository invoices;
    private final PaymentService payments;

    public CashSheetService(CashSheetRepository sheets, CashSheetLineRepository lines,
                            CashSheetTopUpRepository topUps, ProfileRepository profiles,
                            EnterpriseRepository enterprises, ConstructionBudgetRepository budgets,
                            AuthContext authContext, AttendanceZone zone,
                            ConstructionInvoiceRepository invoices, PaymentService payments) {
        this.sheets = sheets;
        this.lines = lines;
        this.topUps = topUps;
        this.profiles = profiles;
        this.enterprises = enterprises;
        this.budgets = budgets;
        this.authContext = authContext;
        this.zone = zone;
        this.invoices = invoices;
        this.payments = payments;
    }

    // ── leitura ───────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<CashSheetSummaryDTO> list(@Nullable UUID managerId, @Nullable CashSheetStatus status) {
        List<CashSheet> found = (managerId != null
                ? sheets.findByManagerIdOrderByYearDescNumberDesc(managerId)
                : sheets.findAllByOrderByYearDescNumberDesc())
                .stream()
                .filter(sheet -> status == null || sheet.getStatus() == status)
                .toList();
        if (found.isEmpty()) return List.of();

        List<UUID> ids = found.stream().map(CashSheet::getId).toList();
        Map<UUID, List<CashSheetLine>> linesBySheet = lines.findBySheetIdIn(ids).stream()
                .collect(Collectors.groupingBy(CashSheetLine::getSheetId));
        Map<UUID, List<CashSheetTopUp>> topUpsBySheet = topUps.findBySheetIdIn(ids).stream()
                .collect(Collectors.groupingBy(CashSheetTopUp::getSheetId));
        Map<UUID, String> names = namesOf(found.stream().map(CashSheet::getManagerId).collect(Collectors.toSet()));

        return found.stream()
                .map(sheet -> summary(sheet, names.get(sheet.getManagerId()),
                        linesBySheet.getOrDefault(sheet.getId(), List.of()),
                        topUpsBySheet.getOrDefault(sheet.getId(), List.of())))
                .toList();
    }

    @Transactional(readOnly = true)
    public CashSheetDetailDTO get(UUID sheetId) {
        return detail(sheetOf(sheetId));
    }

    // ── a folha ───────────────────────────────────────────────

    /** Abre a próxima folha: transporte = saldo gravado da última (0 na primeira). */
    public CashSheetDetailDTO open(CashSheetCreateRequestDTO dto) {
        Profile manager = siteManagerOf(dto.managerId());
        if (sheets.existsByManagerIdAndStatus(manager.getId(), CashSheetStatus.OPEN)) {
            throw new BusinessException(ErrorCode.CASH_SHEET_ALREADY_OPEN);
        }

        int year = zone.today().getYear();
        int number = sheets.findFirstByManagerIdAndYearOrderByNumberDesc(manager.getId(), year)
                .map(last -> last.getNumber() + 1)
                .orElse(1);
        BigDecimal opening = sheets.findFirstByManagerIdOrderByYearDescNumberDesc(manager.getId())
                .map(CashSheet::getClosingBalance)
                .orElse(BigDecimal.ZERO);

        CashSheet sheet = new CashSheet();
        sheet.setManagerId(manager.getId());
        sheet.setYear(year);
        sheet.setNumber(number);
        sheet.setOpeningBalance(opening);
        sheet.setStatus(CashSheetStatus.OPEN);
        return detail(sheets.save(sheet));
    }

    public CashSheetDetailDTO patch(UUID sheetId, CashSheetPatchRequestDTO dto) {
        CashSheet sheet = sheetOf(sheetId);
        if (dto.openingBalance() != null && dto.openingBalance().compareTo(sheet.getOpeningBalance()) != 0) {
            if (!isFirst(sheet)) throw new BusinessException(ErrorCode.CASH_OPENING_BALANCE_LOCKED);
            requireOpen(sheet);
            sheet.setOpeningBalance(dto.openingBalance());
        }
        if (dto.notes() != null) {
            sheet.setNotes(dto.notes().isBlank() ? null : dto.notes().trim());
        }
        return detail(sheets.save(sheet));
    }

    /** Grava o saldo (o transporte da seguinte) e quem verificou. */
    public CashSheetDetailDTO close(UUID sheetId) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        sheet.setClosingBalance(balanceOf(sheet,
                lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(sheetId),
                topUps.findBySheetIdOrderByReceivedOnAscCreatedAtAsc(sheetId)));
        sheet.setStatus(CashSheetStatus.CLOSED);
        sheet.setClosedAt(OffsetDateTime.now());
        sheet.setClosedBy(authContext.currentProfileId().orElse(null));
        return detail(sheets.save(sheet));
    }

    /**
     * Só a última folha do gestor: reabrir uma do meio deixava o transporte da seguinte a não
     * bater. Sendo a última, não pode haver outra aberta.
     */
    public CashSheetDetailDTO reopen(UUID sheetId) {
        CashSheet sheet = sheetOf(sheetId);
        if (sheet.isOpen() || !isLast(sheet)) {
            throw new BusinessException(ErrorCode.CASH_SHEET_REOPEN_NOT_LAST);
        }
        sheet.setStatus(CashSheetStatus.OPEN);
        sheet.setClosingBalance(null);
        sheet.setClosedAt(null);
        sheet.setClosedBy(null);
        return detail(sheets.save(sheet));
    }

    // ── despesas ──────────────────────────────────────────────

    /** Com {@code invoiceId}, a despesa nasce já associada — e a fatura paga — na mesma transação. */
    public CashSheetDetailDTO addLine(UUID sheetId, CashSheetLineRequestDTO dto) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        CashSheetLine line = new CashSheetLine();
        line.setSheetId(sheetId);
        line.setRegisteredBy(authContext.currentProfileId().orElse(null));
        apply(line, dto);
        lines.save(line);
        if (dto.invoiceId() != null) {
            link(sheet, line, dto.invoiceId());
        }
        return detail(sheet);
    }

    public CashSheetDetailDTO updateLine(UUID sheetId, UUID lineId, CashSheetLineRequestDTO dto) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        CashSheetLine line = lineOf(sheetId, lineId);
        // Com fatura, o valor está preso ao líquido dela (e ao pagamento): desassocia-se primeiro.
        if (line.getInvoiceId() != null && line.getAmount().compareTo(dto.amount()) != 0) {
            throw new BusinessException(ErrorCode.CASH_INVOICE_AMOUNT_MISMATCH,
                    "A despesa tem uma fatura associada — desassocia-a antes de mudar o valor");
        }
        apply(line, dto);
        lines.save(line);
        return detail(sheet);
    }

    /** Apagar uma despesa com fatura desassocia-a primeiro: o pagamento sai e a fatura volta a por pagar. */
    public CashSheetDetailDTO deleteLine(UUID sheetId, UUID lineId) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        CashSheetLine line = lineOf(sheetId, lineId);
        UUID paymentId = line.getPaymentId();
        lines.delete(line);
        if (paymentId != null) {
            payments.deleteForCashSheet(paymentId);
        }
        return detail(sheet);
    }

    // ── a fatura da despesa (fase 3) ──────────────────────────

    /** O máximo de candidatas devolvidas — é uma escolha à mão, não uma pesquisa. */
    static final int MAX_CANDIDATES = 50;

    /**
     * Faturas que podem pagar esta despesa: líquido igual ao valor, sem pagamentos, não ligadas a
     * outra despesa. Não se exige obra (decisão de 2026-12-09) — as da obra da despesa vêm primeiro.
     */
    @Transactional(readOnly = true)
    public List<CashSheetInvoiceCandidateDTO> invoiceCandidates(UUID sheetId, UUID lineId) {
        CashSheetLine line = lineOf(sheetId, lineId);
        List<ConstructionInvoice> found = invoices.findCashSheetCandidates(line.getAmount()).stream()
                .filter(invoice -> invoice.getDocumentType() != ConstructionInvoice.DocumentType.CREDIT_NOTE)
                .toList();
        Map<UUID, BigDecimal> net = payments.netAmounts(found);
        UUID lineEnterprise = line.getEnterpriseId();
        return found.stream()
                .filter(invoice -> net.containsKey(invoice.getId())
                        && net.get(invoice.getId()).compareTo(line.getAmount()) == 0)
                .map(invoice -> {
                    Enterprise enterprise = invoice.getEnterprise();
                    UUID enterpriseId = enterprise != null ? enterprise.getId() : null;
                    return new CashSheetInvoiceCandidateDTO(
                            invoice.getId(),
                            invoice.getInvoiceNumber(),
                            invoice.getInvoiceDate(),
                            invoice.getSupplierName(),
                            enterpriseId,
                            enterprise != null ? enterprise.getName() : null,
                            invoice.getBudget() != null ? invoice.getBudget().getName() : null,
                            net.get(invoice.getId()),
                            lineEnterprise != null && lineEnterprise.equals(enterpriseId));
                })
                // estável: dentro de cada grupo fica a ordem da query (mais recentes primeiro)
                .sorted(Comparator.comparing(candidate -> !candidate.sameEnterprise()))
                .limit(MAX_CANDIDATES)
                .toList();
    }

    /** Quantas das últimas faturas se mostram ao lançar uma despesa. */
    static final int MAX_RECENT = 20;

    /**
     * As últimas faturas carregadas que ainda se podem associar a uma despesa nova (sem pagamentos,
     * não ligadas a outra). Ao contrário das candidatas, não há valor com que comparar: é a fatura
     * que preenche a despesa. Pede-se mais do que se mostra porque as anuladas por NC caem aqui.
     */
    @Transactional(readOnly = true)
    public List<CashSheetRecentInvoiceDTO> recentInvoices() {
        List<ConstructionInvoice> found = invoices.findRecentForCashSheet(PageRequest.of(0, MAX_RECENT * 2)).stream()
                .filter(invoice -> invoice.getDocumentType() != ConstructionInvoice.DocumentType.CREDIT_NOTE)
                .toList();
        Map<UUID, BigDecimal> net = payments.netAmounts(found);
        return found.stream()
                .filter(invoice -> net.containsKey(invoice.getId()) && net.get(invoice.getId()).signum() > 0)
                .limit(MAX_RECENT)
                .map(invoice -> {
                    Enterprise enterprise = invoice.getEnterprise();
                    ConstructionBudget lot = invoice.getBudget();
                    boolean liveLot = lot != null && lot.getDeletedAt() == null;
                    return new CashSheetRecentInvoiceDTO(
                            invoice.getId(),
                            invoice.getInvoiceNumber(),
                            invoice.getInvoiceDate(),
                            invoice.getSupplierName(),
                            invoice.getDescription(),
                            invoice.getScope(),
                            enterprise != null ? enterprise.getId() : null,
                            enterprise != null ? enterprise.getName() : null,
                            liveLot ? lot.getId() : null,
                            liveLot ? lot.getName() : null,
                            net.get(invoice.getId()));
                })
                .toList();
    }

    /**
     * Associa a fatura à despesa e paga-a: um pagamento em numerário, na data da despesa, com a
     * etiqueta da folha na referência e o gestor nas notas. Funciona com a folha fechada — a fatura
     * chega muitas vezes depois de a folha ser verificada, e o saldo não muda.
     */
    public CashSheetDetailDTO linkInvoice(UUID sheetId, UUID lineId, CashSheetLinkInvoiceRequestDTO dto) {
        CashSheet sheet = sheetOf(sheetId);
        CashSheetLine line = lineOf(sheetId, lineId);
        link(sheet, line, dto.invoiceId());
        return detail(sheet);
    }

    private void link(CashSheet sheet, CashSheetLine line, UUID invoiceId) {
        if (line.getInvoiceId() != null) {
            throw new BusinessException(ErrorCode.CASH_INVOICE_ALREADY_LINKED,
                    "A despesa já tem uma fatura associada — desassocia-a primeiro");
        }
        ConstructionInvoice invoice = invoices.findById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.INVOICE_NOT_FOUND));
        if (lines.findByInvoiceId(invoice.getId()).isPresent()) {
            throw new BusinessException(ErrorCode.CASH_INVOICE_ALREADY_LINKED);
        }
        if (payments.paidAmount(invoice.getId()).signum() != 0) {
            throw new BusinessException(ErrorCode.CASH_INVOICE_HAS_PAYMENTS);
        }
        BigDecimal net = payments.netAmount(invoice);
        if (net == null || net.compareTo(line.getAmount()) != 0) {
            throw new BusinessException(ErrorCode.CASH_INVOICE_AMOUNT_MISMATCH);
        }

        String managerName = namesOf(Set.of(sheet.getManagerId())).get(sheet.getManagerId());
        Payment payment = payments.registerAllocated(Map.of(invoice, net), line.getSpentOn(), "NUMERARIO",
                "Folha de caixa " + label(managerName, sheet.getYear(), sheet.getNumber()),
                "Pago por " + (managerName != null ? managerName : "gestor de obra"));
        line.setInvoiceId(invoice.getId());
        line.setPaymentId(payment.getId());
        lines.save(line);
    }

    /** Desassocia: apaga o pagamento que a associação criou e a fatura volta a por pagar. */
    public CashSheetDetailDTO unlinkInvoice(UUID sheetId, UUID lineId) {
        CashSheet sheet = sheetOf(sheetId);
        CashSheetLine line = lineOf(sheetId, lineId);
        UUID paymentId = line.getPaymentId();
        if (line.getInvoiceId() == null && paymentId == null) {
            return detail(sheet);
        }
        line.setInvoiceId(null);
        line.setPaymentId(null);
        lines.save(line);
        if (paymentId != null) {
            payments.deleteForCashSheet(paymentId);
        }
        return detail(sheet);
    }

    // ── entradas de dinheiro ──────────────────────────────────

    public CashSheetDetailDTO addTopUp(UUID sheetId, CashSheetTopUpRequestDTO dto) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        CashSheetTopUp topUp = new CashSheetTopUp();
        topUp.setSheetId(sheetId);
        topUp.setReceivedOn(dto.receivedOn());
        topUp.setMethod(dto.method());
        topUp.setAmount(dto.amount());
        topUp.setBank(trimToNull(dto.bank()));
        topUp.setReference(trimToNull(dto.reference()));
        topUp.setNotes(trimToNull(dto.notes()));
        topUp.setRegisteredBy(authContext.currentProfileId().orElse(null));
        topUps.save(topUp);
        return detail(sheet);
    }

    public CashSheetDetailDTO deleteTopUp(UUID sheetId, UUID topUpId) {
        CashSheet sheet = sheetOf(sheetId);
        requireOpen(sheet);
        CashSheetTopUp topUp = topUps.findById(topUpId)
                .filter(found -> found.getSheetId().equals(sheetId))
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CASH_TOP_UP_NOT_FOUND));
        topUps.delete(topUp);
        return detail(sheet);
    }

    // ── etiqueta ──────────────────────────────────────────────

    /** {@code PG 2026/03}: iniciais do 1.º e do último nome, ano e nº com dois dígitos. */
    public static String label(@Nullable String managerName, int year, int number) {
        return String.format(Locale.ROOT, "%s %d/%02d", initials(managerName), year, number);
    }

    static String initials(@Nullable String name) {
        if (name == null || name.isBlank()) return "?";
        String[] parts = name.trim().split("\\s+");
        String first = parts[0].substring(0, 1);
        String last = parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "";
        return (first + last).toUpperCase(Locale.ROOT);
    }

    // ── regras ────────────────────────────────────────────────

    private void apply(CashSheetLine line, CashSheetLineRequestDTO dto) {
        line.setSpentOn(dto.spentOn());
        line.setDescription(dto.description().trim());
        line.setAmount(dto.amount());
        line.setEnterpriseId(dto.enterpriseId());
        line.setBudgetId(lotFor(dto.enterpriseId(), dto.budgetId()));
    }

    /**
     * Despesa da empresa: sem lote. Obra com um lote vivo: esse. Com vários: obrigatório (CASH_013),
     * e tem de ser um lote vivo da obra.
     */
    private @Nullable UUID lotFor(@Nullable UUID enterpriseId, @Nullable UUID budgetId) {
        if (enterpriseId == null) {
            if (budgetId != null) throw new BusinessException(ErrorCode.BUDGET_LOT_NOT_FOUND);
            return null;
        }
        if (!enterprises.existsById(enterpriseId)) {
            throw ResourceNotFoundException.enterprise(enterpriseId.toString());
        }
        List<ConstructionBudget> live = liveLotsOf(enterpriseId);
        if (budgetId != null) {
            return live.stream()
                    .map(ConstructionBudget::getId)
                    .filter(budgetId::equals)
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(ErrorCode.BUDGET_LOT_NOT_FOUND));
        }
        if (live.size() > 1) throw new BusinessException(ErrorCode.CASH_BUDGET_REQUIRED);
        return live.isEmpty() ? null : live.get(0).getId();
    }

    private List<ConstructionBudget> liveLotsOf(UUID enterpriseId) {
        return budgets.findByEnterpriseIdOrderBySortOrderAscCreatedAtAsc(enterpriseId).stream()
                .filter(lot -> lot.getDeletedAt() == null)
                .toList();
    }

    private Profile siteManagerOf(UUID profileId) {
        return profiles.findById(profileId)
                .filter(profile -> profile.getRole() == ProfileRole.SITE_MANAGER)
                .filter(profile -> profile.getAccountStatus() != AccountStatus.deleted)
                .orElseThrow(() -> new BusinessException(ErrorCode.CASH_NOT_SITE_MANAGER));
    }

    private CashSheet sheetOf(UUID sheetId) {
        return sheets.findById(sheetId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CASH_SHEET_NOT_FOUND));
    }

    private CashSheetLine lineOf(UUID sheetId, UUID lineId) {
        return lines.findById(lineId)
                .filter(line -> line.getSheetId().equals(sheetId))
                .orElseThrow(() -> new ResourceNotFoundException(ErrorCode.CASH_LINE_NOT_FOUND));
    }

    private static void requireOpen(CashSheet sheet) {
        if (!sheet.isOpen()) throw new BusinessException(ErrorCode.CASH_SHEET_CLOSED);
    }

    private boolean isFirst(CashSheet sheet) {
        List<CashSheet> all = sheets.findByManagerIdOrderByYearDescNumberDesc(sheet.getManagerId());
        return all.isEmpty() || all.get(all.size() - 1).getId().equals(sheet.getId());
    }

    private boolean isLast(CashSheet sheet) {
        return sheets.findFirstByManagerIdOrderByYearDescNumberDesc(sheet.getManagerId())
                .map(last -> last.getId().equals(sheet.getId()))
                .orElse(false);
    }

    static BigDecimal balanceOf(CashSheet sheet, Collection<CashSheetLine> sheetLines,
                                Collection<CashSheetTopUp> sheetTopUps) {
        return sheet.getOpeningBalance().add(sumTopUps(sheetTopUps)).subtract(sumLines(sheetLines));
    }

    private static BigDecimal sumLines(Collection<CashSheetLine> sheetLines) {
        return sheetLines.stream().map(CashSheetLine::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal sumTopUps(Collection<CashSheetTopUp> sheetTopUps) {
        return sheetTopUps.stream().map(CashSheetTopUp::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static @Nullable String trimToNull(@Nullable String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    // ── montagem dos DTOs ─────────────────────────────────────

    private CashSheetSummaryDTO summary(CashSheet sheet, @Nullable String managerName,
                                        List<CashSheetLine> sheetLines, List<CashSheetTopUp> sheetTopUps) {
        LocalDate from = sheetLines.stream().map(CashSheetLine::getSpentOn).min(Comparator.naturalOrder()).orElse(null);
        LocalDate to = sheetLines.stream().map(CashSheetLine::getSpentOn).max(Comparator.naturalOrder()).orElse(null);
        return new CashSheetSummaryDTO(
                sheet.getId(),
                label(managerName, sheet.getYear(), sheet.getNumber()),
                sheet.getManagerId(),
                managerName,
                sheet.getYear(),
                sheet.getNumber(),
                from,
                to,
                sheet.getOpeningBalance(),
                sumTopUps(sheetTopUps),
                sumLines(sheetLines),
                balanceOf(sheet, sheetLines, sheetTopUps),
                sheet.getStatus(),
                sheet.getClosedAt());
    }

    private CashSheetDetailDTO detail(CashSheet sheet) {
        List<CashSheetLine> sheetLines = lines.findBySheetIdOrderBySpentOnAscCreatedAtAsc(sheet.getId());
        List<CashSheetTopUp> sheetTopUps = topUps.findBySheetIdOrderByReceivedOnAscCreatedAtAsc(sheet.getId());

        Set<UUID> people = new HashSet<>();
        people.add(sheet.getManagerId());
        if (sheet.getClosedBy() != null) people.add(sheet.getClosedBy());
        Map<UUID, String> names = namesOf(people);

        return new CashSheetDetailDTO(
                summary(sheet, names.get(sheet.getManagerId()), sheetLines, sheetTopUps),
                sheet.getClosingBalance(),
                sheet.getClosedBy() != null ? names.get(sheet.getClosedBy()) : null,
                sheet.getNotes(),
                isFirst(sheet),
                isLast(sheet),
                lineDTOs(sheetLines),
                sheetTopUps.stream().map(CashSheetService::topUpDTO).toList());
    }

    private List<CashSheetLineDTO> lineDTOs(List<CashSheetLine> sheetLines) {
        Set<UUID> invoiceIds = sheetLines.stream()
                .map(CashSheetLine::getInvoiceId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, ConstructionInvoice> invoiceById = invoiceIds.isEmpty() ? Map.of()
                : invoices.findAllById(invoiceIds).stream()
                        .collect(Collectors.toMap(ConstructionInvoice::getId, invoice -> invoice));

        // As obras das linhas e das faturas ligadas: as duas precisam do nome e da contagem de lotes.
        Set<UUID> enterpriseIds = new HashSet<>();
        sheetLines.stream().map(CashSheetLine::getEnterpriseId).filter(Objects::nonNull).forEach(enterpriseIds::add);
        invoiceById.values().stream().map(ConstructionInvoice::getEnterpriseId).filter(Objects::nonNull)
                .forEach(enterpriseIds::add);

        Map<UUID, String> enterpriseNames = enterpriseIds.isEmpty() ? Map.of()
                : enterprises.findAllById(enterpriseIds).stream()
                        .collect(Collectors.toMap(Enterprise::getId, Enterprise::getName));
        // "Obra - Lote X" só em obras com mais de um lote vivo — a regra da pesquisa global.
        Map<UUID, Long> liveLotCount = enterpriseIds.isEmpty() ? Map.of()
                : budgets.findByEnterpriseIdInAndDeletedAtIsNullOrderBySortOrderAsc(enterpriseIds).stream()
                        .collect(Collectors.groupingBy(lot -> lot.getEnterprise().getId(), Collectors.counting()));
        Set<UUID> budgetIds = new HashSet<>();
        sheetLines.stream().map(CashSheetLine::getBudgetId).filter(Objects::nonNull).forEach(budgetIds::add);
        invoiceById.values().stream().map(ConstructionInvoice::getBudget).filter(Objects::nonNull)
                .map(ConstructionBudget::getId).forEach(budgetIds::add);
        Map<UUID, String> budgetNames = budgetIds.isEmpty() ? Map.of()
                : budgets.findAllById(budgetIds).stream()
                        .collect(Collectors.toMap(ConstructionBudget::getId, ConstructionBudget::getName));

        List<CashSheetLineDTO> result = new ArrayList<>(sheetLines.size());
        for (CashSheetLine line : sheetLines) {
            UUID enterpriseId = line.getEnterpriseId();
            ConstructionInvoice invoice = line.getInvoiceId() != null ? invoiceById.get(line.getInvoiceId()) : null;
            UUID invoiceEnterpriseId = invoice != null ? invoice.getEnterpriseId() : null;
            UUID invoiceBudgetId = invoice != null ? invoice.getBudgetId() : null;
            // O que a fatura ainda não sabe, diz a despesa: a obra de uma por identificar, e o lote
            // de uma que só tem obra. Uma fatura da empresa continua a ser da empresa.
            if (invoice != null && invoice.getScope() == ConstructionInvoice.Scope.UNIDENTIFIED) {
                invoiceEnterpriseId = enterpriseId;
                invoiceBudgetId = line.getBudgetId();
            } else if (invoiceEnterpriseId != null && invoiceBudgetId == null
                    && invoiceEnterpriseId.equals(enterpriseId)) {
                invoiceBudgetId = line.getBudgetId();
            }
            result.add(new CashSheetLineDTO(
                    line.getId(),
                    line.getSpentOn(),
                    line.getDescription(),
                    enterpriseId,
                    enterpriseId != null ? enterpriseNames.get(enterpriseId) : null,
                    line.getBudgetId(),
                    lotName(enterpriseId, line.getBudgetId(), liveLotCount, budgetNames),
                    line.getAmount(),
                    line.getInvoiceId(),
                    invoice != null ? invoice.getInvoiceNumber() : null,
                    invoiceEnterpriseId != null ? enterpriseNames.get(invoiceEnterpriseId) : null,
                    lotName(invoiceEnterpriseId, invoiceBudgetId, liveLotCount, budgetNames),
                    line.getPaymentId()));
        }
        return result;
    }

    private static @Nullable String lotName(@Nullable UUID enterpriseId, @Nullable UUID budgetId,
                                            Map<UUID, Long> liveLotCount, Map<UUID, String> budgetNames) {
        boolean showLot = enterpriseId != null && liveLotCount.getOrDefault(enterpriseId, 0L) > 1;
        return showLot && budgetId != null ? budgetNames.get(budgetId) : null;
    }

    private static CashSheetTopUpDTO topUpDTO(CashSheetTopUp topUp) {
        return new CashSheetTopUpDTO(topUp.getId(), topUp.getReceivedOn(), topUp.getMethod(), topUp.getAmount(),
                topUp.getBank(), topUp.getReference(), topUp.getNotes());
    }

    private Map<UUID, String> namesOf(Set<UUID> profileIds) {
        return profiles.findAllById(profileIds).stream()
                .collect(Collectors.toMap(Profile::getId, Profile::getName, (a, b) -> a));
    }
}
