package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.CatedraError;
import com.valeartola.turnos.domain.exception.CatedraException;
import com.valeartola.turnos.domain.exception.InvalidReservationStateException;
import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.out.CatedraAppointmentsGateway;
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
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CancelReservationUseCaseImplTest {

    private static final User USER = new User(7L, "mechi", "hash", "Vale", "Artola",
            "vale@example.com", null, true, "es", Set.of("ROLE_USER"), Instant.now());

    @Mock private UserRepository userRepository;
    @Mock private ReservationProcessRepository processes;
    @Mock private CatedraAppointmentsGateway catedra;

    @InjectMocks
    private CancelReservationUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        when(userRepository.findByLogin("mechi")).thenReturn(Optional.of(USER));
        when(processes.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static ReservationProcess withStatus(ReservationStatus status) {
        return new ReservationProcess(100L, 7L, 15L, LocalDate.of(2026, 12, 7), LocalTime.of(18, 30),
                status, "hold-1", "process-1", "request-1", 8251L, null, null);
    }

    @Test
    void cancelaUnaReservaConfirmadaPropia() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(withStatus(ReservationStatus.CONFIRMED)));

        ReservationProcess result = useCase.cancel("mechi", 100L, "Cambio de planes");

        verify(catedra).cancelAppointment("process-1", "Cambio de planes");
        assertThat(result.status()).isEqualTo(ReservationStatus.CANCELLED);
    }

    @Test
    void unaReservaYaCanceladaDevuelveSuEstadoSinLlamarALaCatedra() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(withStatus(ReservationStatus.CANCELLED)));

        assertThat(useCase.cancel("mechi", 100L, null).status()).isEqualTo(ReservationStatus.CANCELLED);
        verifyNoInteractions(catedra);
    }

    @Test
    void unaReservaNoConfirmadaNoEsCancelable() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(withStatus(ReservationStatus.PHONE_REQUESTED)));

        assertThatThrownBy(() -> useCase.cancel("mechi", 100L, null))
                .isInstanceOf(InvalidReservationStateException.class);
        verifyNoInteractions(catedra);
    }

    @Test
    void unaReservaAjenaSeInformaComoInexistente() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.cancel("mechi", 100L, null))
                .isInstanceOf(ReservationNotFoundException.class);
        verifyNoInteractions(catedra);
    }

    @Test
    void siLaCatedraNoRespondeLaReservaSigueConfirmada() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(withStatus(ReservationStatus.CONFIRMED)));
        when(catedra.cancelAppointment(any(), any()))
                .thenThrow(new CatedraException(CatedraError.UNAVAILABLE, 503));

        assertThatThrownBy(() -> useCase.cancel("mechi", 100L, null)).isInstanceOf(CatedraException.class);
        verify(processes, never()).save(any());
    }
}