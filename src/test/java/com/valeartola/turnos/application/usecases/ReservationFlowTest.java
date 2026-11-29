package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.InvalidReservationStateException;
import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.model.AppointmentEvent;
import com.valeartola.turnos.domain.model.AvailableSlot;
import com.valeartola.turnos.domain.model.Hold;
import com.valeartola.turnos.domain.model.PhoneSubmission;
import com.valeartola.turnos.domain.model.ProfessionalAgenda;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.model.WeeklySchedule;
import com.valeartola.turnos.domain.ports.out.CatalogProvider;
import com.valeartola.turnos.domain.ports.out.CatedraAppointmentsGateway;
import com.valeartola.turnos.domain.ports.out.PhoneSubmissionPublisher;
import com.valeartola.turnos.domain.ports.out.ProcessedEventRepository;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Flujo completo de reservas con los casos de uso reales, sin depender del servicio central:
 * la persistencia es en memoria y la cátedra y el catálogo se simulan.
 */
class ReservationFlowTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
    private static final LocalTime SLOT = LocalTime.of(18, 30);
    private static final User VALE = user(1L, "vale");
    private static final User OTRA = user(2L, "otra");

    private final UserRepository users = mock(UserRepository.class);
    private final CatalogProvider catalog = mock(CatalogProvider.class);
    private final CatedraAppointmentsGateway catedra = mock(CatedraAppointmentsGateway.class);
    private final PhoneSubmissionPublisher publisher = mock(PhoneSubmissionPublisher.class);
    private final InMemoryProcesses processes = new InMemoryProcesses();
    private final InMemoryProcessedEvents processedEvents = new InMemoryProcessedEvents();

    private GetAvailabilityUseCaseImpl availability;
    private StartReservationUseCaseImpl startReservation;
    private ConfirmHoldUseCaseImpl confirmHold;
    private HandleAppointmentEventUseCaseImpl handleEvent;
    private SubmitPhoneUseCaseImpl submitPhone;
    private GetMyReservationsUseCaseImpl myReservations;
    private CancelReservationUseCaseImpl cancelReservation;
    private RecoverPendingReservationsUseCaseImpl recovery;

    @BeforeEach
    void setUp() {
        when(users.findByLogin("vale")).thenReturn(Optional.of(VALE));
        when(users.findByLogin("otra")).thenReturn(Optional.of(OTRA));
        when(catalog.getProfessional(15L)).thenReturn(new ProfessionalAgenda(15L, "Ana Gomez", true, "Clínica",
                List.of(new WeeklySchedule(DayOfWeek.MONDAY, LocalTime.of(18, 0), LocalTime.of(21, 0), 30, true))));
        when(catedra.findOccupancies(any(), any(), any())).thenReturn(List.of());
        when(catedra.createHold(15L, MONDAY, SLOT, "user-1"))
                .thenReturn(new Hold("hold-1", "process-1", "HELD", Instant.now().plusSeconds(600)));

        availability = new GetAvailabilityUseCaseImpl(catalog, catedra);
        startReservation = new StartReservationUseCaseImpl(users, catalog, catedra, processes);
        confirmHold = new ConfirmHoldUseCaseImpl(users, processes, catedra);
        handleEvent = new HandleAppointmentEventUseCaseImpl(processedEvents, processes);
        submitPhone = new SubmitPhoneUseCaseImpl(users, processes, publisher);
        myReservations = new GetMyReservationsUseCaseImpl(users, processes);
        cancelReservation = new CancelReservationUseCaseImpl(users, processes, catedra);
        recovery = new RecoverPendingReservationsUseCaseImpl(processes, catedra);
    }

    @Test
    void reservaConfirmadaMedianteRestYKafka() {
        // Disponibilidad
        assertThat(availability.getAvailability(15L, MONDAY)).extracting(AvailableSlot::startTime).contains(SLOT);

        // REST: hold y confirmación inicial
        Long id = startReservation.start("vale", 15L, MONDAY, SLOT).id();
        assertThat(confirmHold.confirm("vale", id).status()).isEqualTo(ReservationStatus.AWAITING_PHONE_REQUEST);

        // Kafka: la cátedra pide el teléfono
        handleEvent.handle(event("request-1", AppointmentEvent.ADDITIONAL_INFORMATION_REQUESTED, Instant.now().plusSeconds(600)));
        assertThat(myReservations.findOne("vale", id).status()).isEqualTo(ReservationStatus.PHONE_REQUESTED);

        // Kafka: se responde con el teléfono, usando el eventId del pedido
        assertThat(submitPhone.submitPhone("vale", id, "+5492615551234").status())
                .isEqualTo(ReservationStatus.PHONE_SUBMITTED);
        ArgumentCaptor<PhoneSubmission> sent = ArgumentCaptor.forClass(PhoneSubmission.class);
        verify(publisher).publish(sent.capture());
        assertThat(sent.getValue().requestEventId()).isEqualTo("request-1");

        // Kafka: la cátedra confirma
        handleEvent.handle(event("confirmation-1", AppointmentEvent.APPOINTMENT_CONFIRMED, null));
        ReservationProcess confirmed = myReservations.findOne("vale", id);
        assertThat(confirmed.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(confirmed.reservationId()).isEqualTo(8251L);
    }

    @Test
    void reservaVencidaSinCompletarElTelefono() {
        Long id = startReservation.start("vale", 15L, MONDAY, SLOT).id();
        confirmHold.confirm("vale", id);
        // El pedido de teléfono llega con un plazo que ya venció
        handleEvent.handle(event("request-1", AppointmentEvent.ADDITIONAL_INFORMATION_REQUESTED, Instant.now().minusSeconds(60)));
        when(catedra.findAppointments("user-1")).thenReturn(List.of());

        recovery.recover(false);

        assertThat(myReservations.findOne("vale", id).status()).isEqualTo(ReservationStatus.EXPIRED);
        assertThatThrownBy(() -> submitPhone.submitPhone("vale", id, "+5492615551234"))
                .isInstanceOf(InvalidReservationStateException.class);
    }

    @Test
    void unEventoDuplicadoOTardioNoProduceEfectos() {
        Long id = confirmedReservationOf("vale");

        // Mismo evento otra vez, y un vencimiento tardío
        handleEvent.handle(event("confirmation-1", AppointmentEvent.APPOINTMENT_CONFIRMED, null));
        handleEvent.handle(event("expired-1", AppointmentEvent.APPOINTMENT_PROCESS_EXPIRED, null));

        ReservationProcess result = myReservations.findOne("vale", id);
        assertThat(result.status()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(myReservations.findAll("vale")).hasSize(1);
    }

    @Test
    void consultaYCancelacionSinAccesoCruzado() {
        Long id = confirmedReservationOf("vale");

        // Otra usuaria no ve ni cancela la reserva de Vale
        assertThat(myReservations.findAll("otra")).isEmpty();
        assertThatThrownBy(() -> myReservations.findOne("otra", id)).isInstanceOf(ReservationNotFoundException.class);
        assertThatThrownBy(() -> cancelReservation.cancel("otra", id, null)).isInstanceOf(ReservationNotFoundException.class);
        verify(catedra, never()).cancelAppointment(any(), any());

        // La dueña sí puede cancelarla
        assertThat(cancelReservation.cancel("vale", id, "Cambio de planes").status())
                .isEqualTo(ReservationStatus.CANCELLED);
    }

    // ---------- Ayudantes ----------

    private Long confirmedReservationOf(String login) {
        Long id = startReservation.start(login, 15L, MONDAY, SLOT).id();
        confirmHold.confirm(login, id);
        handleEvent.handle(event("request-1", AppointmentEvent.ADDITIONAL_INFORMATION_REQUESTED, Instant.now().plusSeconds(600)));
        submitPhone.submitPhone(login, id, "+5492615551234");
        handleEvent.handle(event("confirmation-1", AppointmentEvent.APPOINTMENT_CONFIRMED, null));
        return id;
    }

    private static AppointmentEvent event(String eventId, String type, Instant expiresAt) {
        return new AppointmentEvent(eventId, type, "process-1", 8251L, null, expiresAt);
    }

    private static User user(Long id, String login) {
        return new User(id, login, "hash", login, "Apellido", login + "@example.com",
                null, true, "es", Set.of("ROLE_USER"), Instant.now());
    }

    /** "Heladera" en memoria: reemplaza a PostgreSQL en este test. */
    static class InMemoryProcesses implements ReservationProcessRepository {
        private final Map<Long, ReservationProcess> data = new LinkedHashMap<>();
        private long nextId = 1;

        @Override
        public ReservationProcess save(ReservationProcess p) {
            ReservationProcess stored = p.id() != null ? p : new ReservationProcess(nextId++, p.userId(),
                    p.professionalId(), p.appointmentDate(), p.startTime(), p.status(), p.holdId(),
                    p.reservationProcessId(), p.requestEventId(), p.reservationId(), p.expiresAt(), p.failureReason());
            data.put(stored.id(), stored);
            return stored;
        }

        @Override
        public Optional<ReservationProcess> findByIdAndUserId(Long id, Long userId) {
            return Optional.ofNullable(data.get(id)).filter(p -> p.userId().equals(userId));
        }

        @Override
        public Optional<ReservationProcess> findByReservationProcessId(String reservationProcessId) {
            return data.values().stream()
                    .filter(p -> reservationProcessId.equals(p.reservationProcessId())).findFirst();
        }

        @Override
        public List<ReservationProcess> findByUserId(Long userId) {
            return data.values().stream().filter(p -> p.userId().equals(userId)).toList();
        }

        @Override
        public List<ReservationProcess> findByStatusIn(Collection<ReservationStatus> statuses) {
            return data.values().stream().filter(p -> statuses.contains(p.status())).toList();
        }
    }

    /** Registro de eventos procesados en memoria. */
    static class InMemoryProcessedEvents implements ProcessedEventRepository {
        private final Set<String> ids = new HashSet<>();

        @Override
        public boolean isProcessed(String eventId) {
            return ids.contains(eventId);
        }

        @Override
        public void markProcessed(String eventId, String eventType) {
            ids.add(eventId);
        }
    }
}