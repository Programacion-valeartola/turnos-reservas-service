package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.InvalidReservationStateException;
import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.exception.UserNotFoundException;
import com.valeartola.turnos.domain.model.PhoneSubmission;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.in.SubmitPhoneUseCase;
import com.valeartola.turnos.domain.ports.out.PhoneSubmissionPublisher;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * Envía el teléfono de un proceso propio en respuesta al pedido de la cátedra.
 * No se valida el formato: lo valida la cátedra (decisión de la consulta 2).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubmitPhoneUseCaseImpl implements SubmitPhoneUseCase {

    private final UserRepository userRepository;
    private final ReservationProcessRepository processes;
    private final PhoneSubmissionPublisher publisher;

    @Override
    public ReservationProcess submitPhone(String login, Long processId, String phoneNumber) {
        User user = userRepository.findByLogin(login).orElseThrow(UserNotFoundException::new);

        // 1. Solo procesos propios
        ReservationProcess process = processes.findByIdAndUserId(processId, user.id())
                .orElseThrow(() -> new ReservationNotFoundException(processId));

        // 2. Tiene que haber un pedido de teléfono pendiente
        if (process.status() != ReservationStatus.PHONE_REQUESTED) {
            throw new InvalidReservationStateException(processId, process.status());
        }

        // 3. Solo hasta expiresAt
        if (process.expiresAt() != null && Instant.now().isAfter(process.expiresAt())) {
            processes.save(process.expired("PROCESS_EXPIRED"));
            throw new InvalidReservationStateException(processId, ReservationStatus.EXPIRED);
        }

        // 4. Se publica con un eventId nuevo en cada envío
        publisher.publish(new PhoneSubmission(
                UUID.randomUUID().toString(),
                process.reservationProcessId(),
                process.holdId(),
                process.requestEventId(),
                phoneNumber.trim(),
                Instant.now()));
        log.info("Teléfono enviado para el proceso {}", processId);   // nunca se registra el número

        // 5. Recién después de publicar, se guarda el nuevo estado
        return processes.save(process.phoneSubmitted());
    }
}