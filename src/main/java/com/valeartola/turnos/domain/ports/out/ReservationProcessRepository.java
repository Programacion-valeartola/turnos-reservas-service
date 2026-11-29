package com.valeartola.turnos.domain.ports.out;

import com.valeartola.turnos.domain.model.ReservationProcess;
import com.valeartola.turnos.domain.model.ReservationStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: guardado de los procesos de reserva. */
public interface ReservationProcessRepository {

    /** Crea o actualiza el proceso y lo devuelve con su id asignado. */
    ReservationProcess save(ReservationProcess process);

    /** Busca un proceso solo si pertenece al usuario indicado (propiedad por usuario). */
    Optional<ReservationProcess> findByIdAndUserId(Long id, Long userId);

    /** Busca el proceso por el identificador que usa la cátedra en los eventos Kafka. */
    Optional<ReservationProcess> findByReservationProcessId(String reservationProcessId);

    /** Todos los procesos de un usuario, del turno más reciente al más antiguo. */
    List<ReservationProcess> findByUserId(Long userId);

    /** Procesos en alguno de los estados indicados (para la recuperación). */
    List<ReservationProcess> findByStatusIn(Collection<ReservationStatus> statuses);
}