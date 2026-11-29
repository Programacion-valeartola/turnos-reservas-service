package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.model.RemoteAppointment;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.in.RecoverPendingReservationsUseCase;
import com.valeartola.turnos.domain.ports.out.CatedraAppointmentsGateway;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Evita procesos imposibles de recuperar ante vencimientos, reinicios o eventos perdidos.
 * - Al iniciar: los procesos en CREATED quedaron interrumpidos (no hay hold confirmado) → FAILED.
 * - Periódicamente: los procesos en curso vencidos se reconcilian con la cátedra por REST.
 * Cada proceso se intenta una vez por pasada; si falla, se registra y se reintenta en la siguiente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecoverPendingReservationsUseCaseImpl implements RecoverPendingReservationsUseCase {

    private static final Set<ReservationStatus> IN_PROGRESS = EnumSet.of(
            ReservationStatus.HELD,
            ReservationStatus.AWAITING_PHONE_REQUEST,
            ReservationStatus.PHONE_REQUESTED,
            ReservationStatus.PHONE_SUBMITTED);

    private final ReservationProcessRepository processes;
    private final CatedraAppointmentsGateway catedra;

    @Override
    public int recover(boolean onStartup) {
        int updated = 0;

        // 1. Al iniciar, ningún pedido de hold puede estar en curso: los CREATED quedaron interrumpidos
        if (onStartup) {
            for (ReservationProcess process : processes.findByStatusIn(EnumSet.of(ReservationStatus.CREATED))) {
                processes.save(process.failed("INTERRUPTED"));
                log.info("Proceso {} interrumpido antes del hold: FAILED", process.id());
                updated++;
            }
        }

        // 2. Procesos en curso cuyo plazo venció: se reconcilian con la cátedra
        Instant now = Instant.now();
        for (ReservationProcess process : processes.findByStatusIn(IN_PROGRESS)) {
            if (process.expiresAt() == null || !now.isAfter(process.expiresAt())) {
                continue;   // todavía en plazo: se espera el evento de Kafka
            }
            try {
                processes.save(reconcile(process));
                updated++;
            } catch (RuntimeException e) {
                // Se registra y se reintenta en la próxima pasada, sin trabar a los demás
                log.warn("No se pudo reconciliar el proceso {}: {}", process.id(), e.getMessage());
            }
        }
        if (updated > 0) {
            log.info("Recuperación de procesos: {} actualizados", updated);
        }
        return updated;
    }

    /** Consulta a la cátedra el estado real del proceso y lo aplica localmente. */
    private ReservationProcess reconcile(ReservationProcess process) {
        Optional<RemoteAppointment> remote = catedra
                .findAppointments(User.externalPatientIdOf(process.userId())).stream()
                .filter(a -> process.reservationProcessId() != null
                        && process.reservationProcessId().equals(a.reservationProcessId()))
                .findFirst();

        if (remote.isPresent() && "CONFIRMED".equals(remote.get().status())) {
            log.info("Proceso {} confirmado en la cátedra (evento perdido): CONFIRMED", process.id());
            return process.confirmed(remote.get().reservationId());
        }
        if (remote.isPresent() && "CANCELLED".equals(remote.get().status())) {
            return process.confirmed(remote.get().reservationId()).cancelled("CANCELLED_IN_CATEDRA");
        }
        log.info("Proceso {} vencido sin reserva confirmada: EXPIRED", process.id());
        return process.expired("EXPIRED_WITHOUT_CONFIRMATION");
    }
}