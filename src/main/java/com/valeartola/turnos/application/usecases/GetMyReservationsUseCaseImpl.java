package com.valeartola.turnos.application.usecases;

import com.valeartola.turnos.domain.exception.ReservationNotFoundException;
import com.valeartola.turnos.domain.exception.UserNotFoundException;
import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.User;
import com.valeartola.turnos.domain.ports.in.GetMyReservationsUseCase;
import com.valeartola.turnos.domain.ports.out.ReservationProcessRepository;
import com.valeartola.turnos.domain.ports.out.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Devuelve solo los procesos del usuario autenticado, a partir de la asociación local.
 * La cátedra devuelve las reservas de toda la cuenta técnica, por eso no se usa para listar.
 * El estado se mantiene actualizado con los eventos de Kafka.
 */
@Component
@RequiredArgsConstructor
public class GetMyReservationsUseCaseImpl implements GetMyReservationsUseCase {

    private final UserRepository userRepository;
    private final ReservationProcessRepository processes;

    @Override
    public List<ReservationProcess> findAll(String login) {
        return processes.findByUserId(currentUser(login).id());
    }

    @Override
    public ReservationProcess findOne(String login, Long processId) {
        return processes.findByIdAndUserId(processId, currentUser(login).id())
                .orElseThrow(() -> new ReservationNotFoundException(processId));
    }

    private User currentUser(String login) {
        return userRepository.findByLogin(login).orElseThrow(UserNotFoundException::new);
    }
}