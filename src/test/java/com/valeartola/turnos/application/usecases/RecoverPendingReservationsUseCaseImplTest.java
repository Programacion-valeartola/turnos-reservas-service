package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.CatedraError;
import com.valeartola.turnos.domain.exception.CatedraException;
import com.valeartola.turnos.domain.model.RemoteAppointment;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.ports.out.CatedraAppointmentsGateway;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecoverPendingReservationsUseCaseImplTest {

    @Mock private ReservationProcessRepository processes;
    @Mock private CatedraAppointmentsGateway catedra;

    @InjectMocks
    private RecoverPendingReservationsUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        when(processes.findByStatusIn(any())).thenReturn(List.of());
        when(processes.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static ReservationProcess process(Long id, String rpId, ReservationStatus status, Instant expiresAt) {
        return new ReservationProcess(id, 7L, 15L, LocalDate.of(2026, 12, 7), LocalTime.of(18, 30),
                status, "hold-" + id, rpId, "request-" + id, null, expiresAt, null);
    }

    private static RemoteAppointment remote(String rpId, String status) {
        return new RemoteAppointment(8251L, rpId, "user-7", LocalDate.of(2026, 12, 7), LocalTime.of(18, 30),
                LocalTime.of(19, 0), 15L, "Ana", "Gomez", status, null);
    }

    private void inProgress(ReservationProcess... list) {
        when(processes.findByStatusIn(argThat(s -> s.contains(ReservationStatus.PHONE_SUBMITTED))))
                .thenReturn(List.of(list));
    }

    private ReservationProcess lastSaved() {
        ArgumentCaptor<ReservationProcess> saved = ArgumentCaptor.forClass(ReservationProcess.class);
        verify(processes).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void alIniciarLosProcesosInterrumpidosEnCreatedPasanAFailed() {
        when(processes.findByStatusIn(argThat(s -> s.contains(ReservationStatus.CREATED))))
                .thenReturn(List.of(process(1L, null, ReservationStatus.CREATED, null)));

        assertThat(useCase.recover(true)).isEqualTo(1);
        assertThat(lastSaved().status()).isEqualTo(ReservationStatus.FAILED);
    }

    @Test
    void unProcesoTodaviaEnPlazoNoSeToca() {
        inProgress(process(2L, "process-2", ReservationStatus.PHONE_SUBMITTED, Instant.now().plusSeconds(300)));

        assertThat(useCase.recover(false)).isZero();
        verifyNoInteractions(catedra);
        verify(processes, never()).save(any());
    }

    @Test
    void siLaCatedraLoTieneConfirmadoSeConfirmaLocalmente() {
        inProgress(process(3L, "process-3", ReservationStatus.PHONE_SUBMITTED, Instant.now().minusSeconds(60)));
        when(catedra.findAppointments("user-7")).thenReturn(List.of(remote("process-3", "CONFIRMED")));

        useCase.recover(false);

        ReservationProcess saved = lastSaved();
        assertThat(saved.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(saved.reservationId()).isEqualTo(8251L);
    }

    @Test
    void siNoHayReservaEnLaCatedraPasaAExpired() {
        inProgress(process(4L, "process-4", ReservationStatus.PHONE_REQUESTED, Instant.now().minusSeconds(60)));
        when(catedra.findAppointments("user-7")).thenReturn(List.of(remote("otro-proceso", "CONFIRMED")));

        useCase.recover(false);

        assertThat(lastSaved().status()).isEqualTo(ReservationStatus.EXPIRED);
    }

    @Test
    void siLaCatedraNoRespondeSeReintentaEnLaProximaPasadaSinCambiarElEstado() {
        inProgress(process(5L, "process-5", ReservationStatus.PHONE_SUBMITTED, Instant.now().minusSeconds(60)));
        when(catedra.findAppointments(any())).thenThrow(new CatedraException(CatedraError.UNAVAILABLE, 503));

        assertThat(useCase.recover(false)).isZero();
        verify(processes, never()).save(any());
    }
}