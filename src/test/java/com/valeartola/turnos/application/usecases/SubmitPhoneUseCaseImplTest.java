package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.InvalidReservationStateException;
import com.valeartola.turnos.domain.exception.MessagingUnavailableException;
import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.model.Hold;
import com.valeartola.turnos.domain.model.PhoneSubmission;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.out.PhoneSubmissionPublisher;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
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
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SubmitPhoneUseCaseImplTest {

    private static final User USER = new User(7L, "mechi", "hash", "Vale", "Artola",
            "vale@example.com", null, true, "es", Set.of("ROLE_USER"), Instant.now());

    @Mock private UserRepository userRepository;
    @Mock private ReservationProcessRepository processes;
    @Mock private PhoneSubmissionPublisher publisher;

    @InjectMocks
    private SubmitPhoneUseCaseImpl useCase;

    @BeforeEach
    void setUp() {
        when(userRepository.findByLogin("mechi")).thenReturn(Optional.of(USER));
        when(processes.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static ReservationProcess requested(Instant expiresAt) {
        return new ReservationProcess(100L, 7L, 15L, LocalDate.of(2026, 12, 7), LocalTime.of(18, 30),
                ReservationStatus.CREATED, null, null, null, null, null, null)
                .withHold(new Hold("hold-1", "process-1", "HELD", expiresAt))
                .awaitingPhoneRequest()
                .phoneRequested("request-event-8a31", expiresAt);
    }

    @Test
    void publicaElTelefonoRespondiendoAlPedidoYPasaAPhoneSubmitted() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(requested(Instant.now().plusSeconds(300))));

        ReservationProcess result = useCase.submitPhone("mechi", 100L, " +5492615551234 ");

        ArgumentCaptor<PhoneSubmission> sent = ArgumentCaptor.forClass(PhoneSubmission.class);
        verify(publisher).publish(sent.capture());
        assertThat(sent.getValue().requestEventId()).isEqualTo("request-event-8a31");
        assertThat(sent.getValue().reservationProcessId()).isEqualTo("process-1");
        assertThat(sent.getValue().phoneNumber()).isEqualTo("+5492615551234");
        assertThat(sent.getValue().eventId()).isNotBlank();
        assertThat(result.status()).isEqualTo(ReservationStatus.PHONE_SUBMITTED);
    }

    @Test
    void unProcesoAjenoSeInformaComoInexistente() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.submitPhone("mechi", 100L, "+5492615551234"))
                .isInstanceOf(ReservationNotFoundException.class);
        verifyNoInteractions(publisher);
    }

    @Test
    void sinPedidoDeTelefonoNoSePuedeEnviar() {
        ReservationProcess held = new ReservationProcess(100L, 7L, 15L, LocalDate.of(2026, 12, 7),
                LocalTime.of(18, 30), ReservationStatus.CREATED, null, null, null, null, null, null)
                .withHold(new Hold("hold-1", "process-1", "HELD", Instant.now().plusSeconds(300)));
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(held));

        assertThatThrownBy(() -> useCase.submitPhone("mechi", 100L, "+5492615551234"))
                .isInstanceOf(InvalidReservationStateException.class);
        verifyNoInteractions(publisher);
    }

    @Test
    void siElProcesoVencioPasaAExpiredSinPublicar() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(requested(Instant.now().minusSeconds(5))));

        assertThatThrownBy(() -> useCase.submitPhone("mechi", 100L, "+5492615551234"))
                .isInstanceOf(InvalidReservationStateException.class);

        ArgumentCaptor<ReservationProcess> saved = ArgumentCaptor.forClass(ReservationProcess.class);
        verify(processes).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ReservationStatus.EXPIRED);
        verifyNoInteractions(publisher);
    }

    @Test
    void siKafkaNoEstaDisponibleNoCambiaElEstado() {
        when(processes.findByIdAndUserId(100L, 7L)).thenReturn(Optional.of(requested(Instant.now().plusSeconds(300))));
        doThrow(new MessagingUnavailableException("sin Kafka", null)).when(publisher).publish(any());

        assertThatThrownBy(() -> useCase.submitPhone("mechi", 100L, "+5492615551234"))
                .isInstanceOf(MessagingUnavailableException.class);
        verify(processes, never()).save(any());
    }
}