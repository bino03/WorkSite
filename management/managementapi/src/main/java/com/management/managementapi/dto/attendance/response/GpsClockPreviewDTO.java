package com.management.managementapi.dto.attendance.response;

import java.util.List;
import java.util.UUID;

import com.management.managementapi.model.enums.TimeDirection;

/**
 * O que o /picar mostra depois de ler a posição. Estar fora não é erro: a lista vem vazia
 * e o ecrã compõe a mensagem.
 *
 * <ul>
 *   <li>{@code candidates} — as obras em cujo raio está, com precisão suficiente, da mais perto para a mais longe;</li>
 *   <li>{@code inaccurate} — sem candidatas, mas a posição cai dentro de algum raio com precisão pior do
 *       que ele: o ecrã diz "GPS impreciso", não "longe";</li>
 *   <li>{@code nearest} — só sem candidatas: a obra mais próxima, para dizer "está a 850 m da Vila X".
 *       Nunca leva as coordenadas da obra (o {@code EMPLOYEE} não tem acesso a obras).</li>
 * </ul>
 */
public record GpsClockPreviewDTO(
        List<Candidate> candidates,
        Nearest nearest,
        boolean inaccurate,
        TimeDirection nextDirection,
        List<TimeEntryResponseDTO> today
) {
    public record Candidate(UUID enterpriseId, String enterpriseName, int distanceM, int radiusM) {}

    public record Nearest(String enterpriseName, int distanceM, int radiusM) {}
}
