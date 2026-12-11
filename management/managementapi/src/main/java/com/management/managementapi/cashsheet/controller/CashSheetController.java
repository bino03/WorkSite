package com.management.managementapi.cashsheet.controller;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.lang.Nullable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.management.managementapi.cashsheet.dto.CashSheetCreateRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetDetailDTO;
import com.management.managementapi.cashsheet.dto.CashSheetInvoiceCandidateDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLineRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetLinkInvoiceRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetPatchRequestDTO;
import com.management.managementapi.cashsheet.dto.CashSheetRecentInvoiceDTO;
import com.management.managementapi.cashsheet.dto.CashSheetSummaryDTO;
import com.management.managementapi.cashsheet.dto.CashSheetTopUpRequestDTO;
import com.management.managementapi.cashsheet.model.CashSheetStatus;
import com.management.managementapi.cashsheet.service.CashSheetService;
import com.management.managementapi.model.enums.EntityType;
import com.management.managementapi.security.AuthContext;
import com.management.managementapi.service.ActivityLogger;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/**
 * Folhas de caixa do gestor de obra. Só {@code ADMIN} — package próprio, fora de
 * {@code enterprises.controller}, para o {@code WorksEndpointsRoleGuardTest} não obrigar a abrir
 * ao {@code ACCOUNTANT} (notes/roadmap/folha-de-caixa.md).
 */
@RestController
@RequestMapping("/cash-sheets")
@PreAuthorize("hasRole('ADMIN')")
public class CashSheetController {

    private final CashSheetService service;
    private final ActivityLogger activityLogger;
    private final AuthContext authContext;

    public CashSheetController(CashSheetService service, ActivityLogger activityLogger, AuthContext authContext) {
        this.service = service;
        this.activityLogger = activityLogger;
        this.authContext = authContext;
    }

    // ── leitura ───────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashSheetSummaryDTO> list(@RequestParam(required = false) UUID managerId,
                                          @RequestParam(required = false) CashSheetStatus status) {
        return service.list(managerId, status);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO get(@PathVariable UUID id) {
        return service.get(id);
    }

    // ── a folha ───────────────────────────────────────────────

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CashSheetDetailDTO> open(@Valid @RequestBody CashSheetCreateRequestDTO dto,
                                                   HttpServletRequest request) {
        CashSheetDetailDTO created = service.open(dto);
        authContext.currentProfileId().ifPresent(uid ->
                activityLogger.logCreate(uid, authContext.currentUserName().orElse("unknown"),
                        EntityType.CASH_SHEET, created.summary().id(), created.summary().label(), request));
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO patch(@PathVariable UUID id, @Valid @RequestBody CashSheetPatchRequestDTO dto,
                                    HttpServletRequest request) {
        return logged(service.patch(id, dto), "edit", request);
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO close(@PathVariable UUID id, HttpServletRequest request) {
        return logged(service.close(id), "close", request);
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO reopen(@PathVariable UUID id, HttpServletRequest request) {
        return logged(service.reopen(id), "reopen", request);
    }

    // ── despesas ──────────────────────────────────────────────

    @PostMapping("/{id}/lines")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CashSheetDetailDTO> addLine(@PathVariable UUID id,
                                                      @Valid @RequestBody CashSheetLineRequestDTO dto,
                                                      HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(logged(service.addLine(id, dto), "add-line", request));
    }

    @PutMapping("/{id}/lines/{lineId}")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO updateLine(@PathVariable UUID id, @PathVariable UUID lineId,
                                         @Valid @RequestBody CashSheetLineRequestDTO dto,
                                         HttpServletRequest request) {
        return logged(service.updateLine(id, lineId, dto), "update-line", request);
    }

    @DeleteMapping("/{id}/lines/{lineId}")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO deleteLine(@PathVariable UUID id, @PathVariable UUID lineId,
                                         HttpServletRequest request) {
        return logged(service.deleteLine(id, lineId), "delete-line", request);
    }

    // ── a fatura da despesa ───────────────────────────────────

    /** As últimas faturas carregadas que se podem associar a uma despesa nova, de qualquer folha. */
    @GetMapping("/recent-invoices")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashSheetRecentInvoiceDTO> recentInvoices() {
        return service.recentInvoices();
    }

    @GetMapping("/{id}/lines/{lineId}/invoice-candidates")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CashSheetInvoiceCandidateDTO> invoiceCandidates(@PathVariable UUID id, @PathVariable UUID lineId) {
        return service.invoiceCandidates(id, lineId);
    }

    @PutMapping("/{id}/lines/{lineId}/invoice")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO linkInvoice(@PathVariable UUID id, @PathVariable UUID lineId,
                                          @Valid @RequestBody CashSheetLinkInvoiceRequestDTO dto,
                                          HttpServletRequest request) {
        return logged(service.linkInvoice(id, lineId, dto), "link-invoice", request);
    }

    @DeleteMapping("/{id}/lines/{lineId}/invoice")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO unlinkInvoice(@PathVariable UUID id, @PathVariable UUID lineId,
                                            HttpServletRequest request) {
        return logged(service.unlinkInvoice(id, lineId), "unlink-invoice", request);
    }

    // ── entradas de dinheiro ──────────────────────────────────

    @PostMapping("/{id}/top-ups")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CashSheetDetailDTO> addTopUp(@PathVariable UUID id,
                                                       @Valid @RequestBody CashSheetTopUpRequestDTO dto,
                                                       HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(logged(service.addTopUp(id, dto), "add-top-up", request));
    }

    @DeleteMapping("/{id}/top-ups/{topUpId}")
    @PreAuthorize("hasRole('ADMIN')")
    public CashSheetDetailDTO deleteTopUp(@PathVariable UUID id, @PathVariable UUID topUpId,
                                          HttpServletRequest request) {
        return logged(service.deleteTopUp(id, topUpId), "delete-top-up", request);
    }

    /** Tudo o que muda a folha fica no activity_log como edição dela, com a ação nos metadados. */
    private CashSheetDetailDTO logged(CashSheetDetailDTO sheet, String action, @Nullable HttpServletRequest request) {
        authContext.currentProfileId().ifPresent(uid ->
                activityLogger.logEdit(uid, authContext.currentUserName().orElse("unknown"),
                        EntityType.CASH_SHEET, sheet.summary().id(), sheet.summary().label(),
                        Map.of("action", action), request));
        return sheet;
    }
}
