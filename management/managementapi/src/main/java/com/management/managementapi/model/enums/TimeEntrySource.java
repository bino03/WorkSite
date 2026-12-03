package com.management.managementapi.model.enums;

/**
 * como a picagem foi registada. O método é um dado do registo, e os outros
 * (posto fixo, …) entram como valores novos sem mexer na tabela —
 * ver notes/roadmap/assiduidade.md, fase 5.
 */
public enum TimeEntrySource {
    /** Registada (ou corrigida) pelo admin no Backoffice. */
    MANUAL,
    /** O próprio funcionário leu o QR da obra (V49, 2026-11-20). */
    QR,
    /** O próprio funcionário picou dentro do raio da obra, pelo GPS do telemóvel (V57, 2026-12-03). No ecrã: "Localização". */
    GPS
}
