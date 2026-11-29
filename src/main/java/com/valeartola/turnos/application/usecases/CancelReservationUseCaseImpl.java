package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.InvalidReservationStateException;
import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.exception.UserNotFoundException;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.in.CancelReservationUseCase;
import com.valeartola.turnos.domain.ports.out.CatedraAppointmentsGateway;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Cancela una reserva confirmada que pertenece al usuario autenticado.
 * Es idempotente: una reserva ya cancelada devuelve su estado actual.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CancelReservationUseCaseImpl implements CancelReservationUseCase {

    private final UserRepository userRepository;
    private final ReservationProcessRepository processes;
    private final CatedraAppointmentsGateway catedra;

    @Override
    public ReservationProcess cancel(String login, Long processId, String reason) {
        User user = userRepository.findByLogin(login).orElseThrow(UserNotFoundException::new);

        // 1. Propiedad: se verifica ANTES de llamar a la cátedra
        ReservationProcess process = processes.findByIdAndUserId(processId, user.id())
                .orElseThrow(() -> new ReservationNotFoundException(processId));

        // 2. Idempotencia: ya cancelada
        if (process.status() == ReservationStatus.CANCELLED) {
            return process;
        }
        // 3. Solo una reserva confirmada es cancelable
        if (process.status() != ReservationStatus.CONFIRMED) {
            throw new InvalidReservationStateException(processId, process.status());
        }

        // 4. Cancelación en la cátedra; si falla, la reserva sigue CONFIRMED
        catedra.cancelAppointment(process.reservationProcessId(), reason);
        log.info("Reserva {} cancelada por el usuario", processId);
        return processes.save(process.cancelled(reason));
    }
}