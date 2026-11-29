package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class GetMyReservationsUseCaseImplTest {

    private static final User USER = new User(7L, "mechi", "hash", "Vale", "Artola",
            "vale@example.com", null, true, "es", Set.of("ROLE_USER"), Instant.now());

    @Mock private UserRepository userRepository;
    @Mock private ReservationProcessRepository processes;

    @InjectMocks
    private GetMyReservationsUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        when(userRepository.findByLogin("mechi")).thenReturn(Optional.of(USER));
    }

    private static ReservationProcess process(Long id, Long userId) {
        return new ReservationProcess(id, userId, 15L, LocalDate.of(2026, 12, 7), LocalTime.of(18, 30),
                ReservationStatus.CONFIRMED, "hold-1", "process-1", "request-1", 8251L, null, null);
    }

    @Test
    void listaSoloLosProcesosDelUsuarioDelToken() {
        when(processes.findByUserId(7L)).thenReturn(List.of(process(100L, 7L), process(101L, 7L)));

        List<ReservationProcess> result = useCase.findAll("mechi");

        assertThat(result).hasSize(2).allMatch(p -> p.userId().equals(7L));
        verify(processes).findByUserId(7L);   // siempre con el id del token, nunca otro
    }

    @Test
    void devuelveUnaReservaPropia() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(process(100L, 7L)));

        assertThat(useCase.findOne("mechi", 100L).reservationId()).isEqualTo(8251L);
    }

    @Test
    void unaReservaAjenaSeInformaComoInexistente() {
        when(processes.findByIdAndUserId(200L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.findOne("mechi", 200L))
                .isInstanceOf(ReservationNotFoundException.class);
    }
}