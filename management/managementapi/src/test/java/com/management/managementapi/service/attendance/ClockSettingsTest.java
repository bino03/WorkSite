package com.management.managementapi.service.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import com.management.managementapi.dto.attendance.request.ClockSettingsUpdateDTO;
import com.management.managementapi.dto.attendance.response.ClockSettingsDTO;
import com.management.managementapi.dto.error.ErrorCode;
import com.management.managementapi.enterprises.model.Enterprise;
import com.management.managementapi.enterprises.model.EnterprisesLocation;
import com.management.managementapi.enterprises.model.enums.EnterPriseStatus;
import com.management.managementapi.enterprises.repository.EnterpriseLocationRepository;
import com.management.managementapi.enterprises.repository.EnterpriseRepository;
import com.management.managementapi.exeption.BusinessException;
import com.management.managementapi.mapper.attendance.TimeEntryMapper;
import com.management.managementapi.model.Location;
import com.management.managementapi.model.attendance.EnterpriseClockSettings;
import com.management.managementapi.repository.ProfileRepository;
import com.management.managementapi.repository.attendance.EmploymentRepository;
import com.management.managementapi.repository.attendance.EnterpriseClockCodeRepository;
import com.management.managementapi.repository.attendance.EnterpriseClockSettingsRepository;
import com.management.managementapi.repository.attendance.RetiredClockCodeRepository;
import com.management.managementapi.repository.attendance.TimeEntryRepository;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

/**
 * Os métodos de picagem de uma obra (V57). O que importa não se perder: uma obra sem
 * linha comporta-se como antes de haver configuração, nunca ficam os dois métodos
 * desligados, e o GPS não se liga sem o centro do raio.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ClockSettingsTest {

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

    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private Enterprise obra;

    @BeforeAll
    static void buildValidator() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        validatorFactory.close();
    }

    private ClockService service() {
        return new ClockService(codeRepository, settingsRepository, locationRepository, retiredRepository,
                alertService, enterpriseRepository, employmentRepository, profileRepository, entryRepository,
                timeEntryService, mapper, new AttendanceZone("Europe/Lisbon"), "https://worksite.example");
    }

    @BeforeEach
    void setUp() {
        obra = new Enterprise();
        obra.setId(UUID.randomUUID());
        obra.setName("Villa Petrus");
        obra.setStatus(EnterPriseStatus.under_construction);
        when(enterpriseRepository.findById(obra.getId())).thenReturn(Optional.of(obra));
        when(settingsRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private void withCoordinates() {
        Location location = new Location();
        location.setLatitude(new BigDecimal("41.295900"));
        location.setLongitude(new BigDecimal("-7.746400"));
        EnterprisesLocation link = EnterprisesLocation.builder().enterprise(obra).location(location).build();
        when(locationRepository.findByEnterpriseId(obra.getId())).thenReturn(Optional.of(link));
    }

    private static void assertCode(Runnable call, ErrorCode expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }

    @Test
    @DisplayName("uma obra sem configuração tem QR ligado, GPS desligado e 100 m — e ler não cria")
    void semLinhaDevolveOmissao() {
        ClockSettingsDTO settings = service().settingsFor(obra.getId());

        assertThat(settings.enterpriseId()).isEqualTo(obra.getId());
        assertThat(settings.qrEnabled()).isTrue();
        assertThat(settings.gpsEnabled()).isFalse();
        assertThat(settings.gpsRadiusM()).isEqualTo(100);
        assertThat(settings.hasCoordinates()).isFalse();
        verify(settingsRepository, never()).save(any());
    }

    @Test
    @DisplayName("o PUT cria a linha na primeira vez e atualiza a mesma depois")
    void putCriaDepoisAtualiza() {
        withCoordinates();

        ClockSettingsDTO created = service().updateSettings(obra.getId(), new ClockSettingsUpdateDTO(true, true, 150));
        assertThat(created.gpsEnabled()).isTrue();
        assertThat(created.gpsRadiusM()).isEqualTo(150);
        assertThat(created.hasCoordinates()).isTrue();

        EnterpriseClockSettings existing = EnterpriseClockSettings.defaultsFor(obra);
        existing.setGpsEnabled(true);
        existing.setGpsRadiusM(150);
        when(settingsRepository.findByEnterpriseId(obra.getId())).thenReturn(Optional.of(existing));

        ClockSettingsDTO updated = service().updateSettings(obra.getId(), new ClockSettingsUpdateDTO(false, true, 300));
        assertThat(updated.qrEnabled()).isFalse();
        assertThat(updated.gpsRadiusM()).isEqualTo(300);
        assertThat(existing.getGpsRadiusM()).isEqualTo(300);
    }

    @Test
    @DisplayName("os dois métodos desligados dão ATT_032 e não gravam")
    void doisDesligadosRecusa() {
        assertCode(() -> service().updateSettings(obra.getId(), new ClockSettingsUpdateDTO(false, false, 100)),
                ErrorCode.CLOCK_NO_METHOD);
        verify(settingsRepository, never()).save(any());
    }

    @Test
    @DisplayName("ligar o GPS numa obra sem coordenadas dá ATT_031")
    void gpsSemCoordenadasRecusa() {
        assertCode(() -> service().updateSettings(obra.getId(), new ClockSettingsUpdateDTO(true, true, 100)),
                ErrorCode.CLOCK_GPS_NO_COORDINATES);

        Location semPonto = new Location();
        EnterprisesLocation link = EnterprisesLocation.builder().enterprise(obra).location(semPonto).build();
        when(locationRepository.findByEnterpriseId(obra.getId())).thenReturn(Optional.of(link));
        assertCode(() -> service().updateSettings(obra.getId(), new ClockSettingsUpdateDTO(true, true, 100)),
                ErrorCode.CLOCK_GPS_NO_COORDINATES);
        verify(settingsRepository, never()).save(any());
    }

    @Test
    @DisplayName("o raio fora de 25-1000 m é um erro de campo (fieldErrors), não chega ao service")
    void raioForaDosLimites() {
        Set<ConstraintViolation<ClockSettingsUpdateDTO>> tooSmall =
                validator.validate(new ClockSettingsUpdateDTO(true, true, 10));
        Set<ConstraintViolation<ClockSettingsUpdateDTO>> tooLarge =
                validator.validate(new ClockSettingsUpdateDTO(true, true, 1001));
        Set<ConstraintViolation<ClockSettingsUpdateDTO>> missing =
                validator.validate(new ClockSettingsUpdateDTO(null, true, 100));

        assertThat(tooSmall).extracting(v -> v.getPropertyPath().toString()).containsExactly("gpsRadiusM");
        assertThat(tooLarge).extracting(v -> v.getPropertyPath().toString()).containsExactly("gpsRadiusM");
        assertThat(missing).extracting(v -> v.getPropertyPath().toString()).containsExactly("qrEnabled");
        assertThat(validator.validate(new ClockSettingsUpdateDTO(true, false, 25))).isEmpty();
    }
}
