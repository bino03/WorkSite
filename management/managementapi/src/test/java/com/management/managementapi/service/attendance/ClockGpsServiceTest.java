package com.management.managementapi.service.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.management.managementapi.dto.attendance.request.GpsClockRequestDTO;
import com.management.managementapi.dto.attendance.request.GpsPositionDTO;
import com.management.managementapi.dto.attendance.response.GpsClockPreviewDTO;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.model.EnterprisesLocation;
import com.management.managementapi.enterprises.model.enums.EnterPriseStatus;
import com.management.managementapi.enterprises.repository.EnterpriseLocationRepository;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.mapper.attendance.TimeEntryMapper;
import com.management.managementapi.model.Location;
import com.management.managementapi.model.Profile;
import com.management.managementapi.model.attendance.Employment;
import com.management.managementapi.model.attendance.EnterpriseClockSettings;
import com.management.managementapi.model.attendance.GpsEvidence;
import com.management.managementapi.model.attendance.TimeEntry;
import com.management.managementapi.model.enums.TimeDirection;
import com.management.managementapi.model.enums.TimeEntrySource;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.repository.attendance.EmploymentRepository;
import com.management.managementapi.repository.attendance.EnterpriseClockCodeRepository;
import com.management.managementapi.repository.attendance.EnterpriseClockSettingsRepository;
import com.management.managementapi.repository.attendance.RetiredClockCodeRepository;
import com.management.managementapi.repository.attendance.TimeEntryRepository;

/**
 * Picar por localização (V57). O que não se pode perder: o POST recalcula tudo a partir
 * da posição (nunca confia no preview), a regra é estrita (distância ≤ raio <em>e</em>
 * precisão ≤ raio), e o preview nunca devolve as coordenadas de uma obra.
 *
 * <p>Villa Petrus fica em (41.2959, -7.7464) com raio de 100 m; 0,0003° de latitude
 * são ~33 m.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClockGpsServiceTest {

    @Mock private EnterpriseClockCodeRepository codeRepository;
    @Mock private EnterpriseClockSettingsRepository settingsRepository;
    @Mock private EnterpriseLocationRepository locationRepository;
    @Mock private RetiredClockCodeRepository retiredRepository;
    @Mock private RetiredClockCodeAlertService alertService;
    @Mock private EnterpriseRepository enterpriseRepository;
    @Mock private EmploymentRepository employmentRepository;
    @Mock private ProfileRepository profileRepository;
    @Mock private TimeEntryRepository entryRepository;
    @Mock private TimeEntryService timeEntryService;
    @Mock private TimeEntryMapper mapper;

    private static final UUID ANA = UUID.randomUUID();
    private static final double LAT = 41.2959;
    private static final double LNG = -7.7464;

    private final List<TimeEntry> hoje = new ArrayList<>();
    private final List<EnterpriseClockSettings> comGps = new ArrayList<>();
    private final List<EnterprisesLocation> pontos = new ArrayList<>();
    private Enterprise obra;
    private EnterpriseClockSettings settings;

    private ClockService service() {
        return new ClockService(codeRepository, settingsRepository, locationRepository, retiredRepository,
                alertService, enterpriseRepository, employmentRepository, profileRepository, entryRepository,
                timeEntryService, mapper, new AttendanceZone("Europe/Lisbon"), "https://worksite.example");
    }

    @BeforeEach
    void setUp() {
        hoje.clear();
        comGps.clear();
        pontos.clear();
        when(settingsRepository.findByGpsEnabledTrue()).thenReturn(comGps);
        when(locationRepository.findByEnterpriseIdInWithLocation(anyList())).thenAnswer(call -> {
            List<UUID> ids = call.getArgument(0);
            return pontos.stream().filter(link -> ids.contains(link.getEnterprise().getId())).toList();
        });

        obra = obraComGps("Villa Petrus", LAT, LNG, 100);
        settings = comGps.get(0);

        Employment employment = new Employment();
        employment.setHiredAt(LocalDate.of(2020, 1, 1));
        when(employmentRepository.findByProfileId(ANA)).thenReturn(Optional.of(employment));
        Profile ana = new Profile();
        ana.setId(ANA);
        ana.setName("Ana");
        when(profileRepository.findById(ANA)).thenReturn(Optional.of(ana));
        when(entryRepository.findForProfileBetween(eq(ANA), any(), any())).thenReturn(hoje);
    }

    private Enterprise obraComGps(String name, double lat, double lng, int radius) {
        Enterprise enterprise = new Enterprise();
        enterprise.setId(UUID.randomUUID());
        enterprise.setName(name);
        enterprise.setStatus(EnterPriseStatus.under_construction);
        when(enterpriseRepository.findById(enterprise.getId())).thenReturn(Optional.of(enterprise));

        EnterpriseClockSettings gps = EnterpriseClockSettings.defaultsFor(enterprise);
        gps.setGpsEnabled(true);
        gps.setGpsRadiusM(radius);
        comGps.add(gps);
        when(settingsRepository.findByEnterpriseId(enterprise.getId())).thenReturn(Optional.of(gps));

        Location location = new Location();
        location.setLatitude(BigDecimal.valueOf(lat));
        location.setLongitude(BigDecimal.valueOf(lng));
        EnterprisesLocation link = EnterprisesLocation.builder().enterprise(enterprise).location(location).build();
        pontos.add(link);
        when(locationRepository.findByEnterpriseId(enterprise.getId())).thenReturn(Optional.of(link));
        return enterprise;
    }

    private static GpsPositionDTO at(double lat, double lng, int accuracy) {
        return new GpsPositionDTO(BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), accuracy);
    }

    private GpsClockRequestDTO picar(double lat, double lng, int accuracy, TimeDirection direction) {
        return new GpsClockRequestDTO(obra.getId(), BigDecimal.valueOf(lat), BigDecimal.valueOf(lng), accuracy,
                direction);
    }

    private static void assertCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    private void nadaGravado() {
        verify(timeEntryService, never()).registerByClock(any(), any(), any(), any(), any(), any(), any());
    }

    // ── POST ──────────────────────────────────

    @Test
    @DisplayName("dentro do raio pica com source GPS, razão 'Localização' e a evidência recalculada")
    void dentroPica() {
        service().clockGps(picar(LAT + 0.0003, LNG, 12, TimeDirection.IN), ANA);

        ArgumentCaptor<GpsEvidence> evidence = ArgumentCaptor.forClass(GpsEvidence.class);
        verify(timeEntryService).registerByClock(any(Profile.class), eq(obra), eq(TimeDirection.IN),
                any(OffsetDateTime.class), eq(TimeEntrySource.GPS), eq("Localização"), evidence.capture());
        assertThat(evidence.getValue().distanceM()).isBetween(32, 34);
        assertThat(evidence.getValue().accuracyM()).isEqualTo(12);
        assertThat(evidence.getValue().latitude().scale()).isEqualTo(6);
        assertThat(evidence.getValue().latitude()).isEqualByComparingTo("41.296200");
    }

    @Test
    @DisplayName("fora do raio dá ATT_027")
    void foraRecusa() {
        assertCode(() -> service().clockGps(picar(LAT + 0.02, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_GPS_OUT_OF_RANGE);
        nadaGravado();
    }

    @Test
    @DisplayName("precisão pior do que o raio dá ATT_028, mesmo com o ponto no centro")
    void imprecisoRecusa() {
        assertCode(() -> service().clockGps(picar(LAT, LNG, 150, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_GPS_INACCURATE);
        nadaGravado();
    }

    @Test
    @DisplayName("obra sem GPS ligado, ou sem coordenadas, dá ATT_029")
    void obraSemGpsRecusa() {
        settings.setGpsEnabled(false);
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_GPS_DISABLED);

        settings.setGpsEnabled(true);
        when(locationRepository.findByEnterpriseId(obra.getId())).thenReturn(Optional.empty());
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_GPS_DISABLED);
        nadaGravado();
    }

    @Test
    @DisplayName("obra arquivada dá ATT_021")
    void obraFechadaRecusa() {
        obra.setStatus(EnterPriseStatus.archived);
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_ENTERPRISE_CLOSED);
        nadaGravado();
    }

    @Test
    @DisplayName("a direção e o intervalo mínimo valem como no QR")
    void direcaoEIntervaloComoNoQr() {
        hoje.add(entrada(OffsetDateTime.now(ZoneOffset.UTC).minusHours(2)));
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_STALE_DIRECTION);

        hoje.clear();
        hoje.add(entrada(OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(20)));
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.OUT), ANA),
                ErrorCode.CLOCK_TOO_SOON);
        nadaGravado();
    }

    @Test
    @DisplayName("sem ficha de emprego dá ATT_022, também no preview")
    void semFichaRecusa() {
        when(employmentRepository.findByProfileId(ANA)).thenReturn(Optional.empty());
        assertCode(() -> service().clockGps(picar(LAT, LNG, 12, TimeDirection.IN), ANA),
                ErrorCode.CLOCK_NOT_EMPLOYED);
        assertCode(() -> service().previewGps(at(LAT, LNG, 12), ANA), ErrorCode.CLOCK_NOT_EMPLOYED);
    }

    private static TimeEntry entrada(OffsetDateTime at) {
        TimeEntry entry = new TimeEntry();
        entry.setDirection(TimeDirection.IN);
        entry.setHappenedAt(at);
        return entry;
    }

    // ── Preview ───────────────────────────────

    @Test
    @DisplayName("no raio de duas obras, as duas são candidatas, da mais perto para a mais longe")
    void previewDuasObras() {
        Enterprise vizinha = obraComGps("Vila Aleu", LAT + 0.0006, LNG, 100);

        GpsClockPreviewDTO preview = service().previewGps(at(LAT + 0.0004, LNG, 12), ANA);

        assertThat(preview.candidates()).extracting(GpsClockPreviewDTO.Candidate::enterpriseId)
                .containsExactly(vizinha.getId(), obra.getId());
        assertThat(preview.nearest()).isNull();
        assertThat(preview.inaccurate()).isFalse();
        assertThat(preview.nextDirection()).isEqualTo(TimeDirection.IN);
    }

    @Test
    @DisplayName("longe de tudo: sem candidatas, e a obra mais próxima com nome, distância e raio")
    void previewLonge() {
        GpsClockPreviewDTO preview = service().previewGps(at(LAT + 0.018, LNG, 12), ANA);

        assertThat(preview.candidates()).isEmpty();
        assertThat(preview.inaccurate()).isFalse();
        assertThat(preview.nearest().enterpriseName()).isEqualTo("Villa Petrus");
        assertThat(preview.nearest().distanceM()).isBetween(1990, 2010);
        assertThat(preview.nearest().radiusM()).isEqualTo(100);
        // O record não tem onde pôr coordenadas da obra; este teste parte se alguém lhas acrescentar.
        assertThat(GpsClockPreviewDTO.Nearest.class.getRecordComponents()).hasSize(3);
    }

    @Test
    @DisplayName("dentro do raio mas com precisão pior do que ele: impreciso, não longe")
    void previewImpreciso() {
        GpsClockPreviewDTO preview = service().previewGps(at(LAT + 0.0003, LNG, 150), ANA);

        assertThat(preview.candidates()).isEmpty();
        assertThat(preview.inaccurate()).isTrue();
    }

    @Test
    @DisplayName("obras fechadas ou sem coordenadas não entram na deteção nem no 'options'")
    void obrasForaDaDetecao() {
        obra.setStatus(EnterPriseStatus.archived);
        assertThat(service().previewGps(at(LAT, LNG, 12), ANA).candidates()).isEmpty();
        assertThat(service().options().gpsAvailable()).isFalse();

        obra.setStatus(EnterPriseStatus.under_construction);
        assertThat(service().options().gpsAvailable()).isTrue();

        pontos.get(0).getLocation().setLatitude(null);
        assertThat(service().options().gpsAvailable()).isFalse();
    }
}
