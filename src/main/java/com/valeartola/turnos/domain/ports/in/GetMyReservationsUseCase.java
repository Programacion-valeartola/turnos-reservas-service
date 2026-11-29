package com.valeartola.turnos.domain.ports.in;

import com.valeartola.turnos.domain.model.ReservationProcess;

import java.util.List;

/** Puerto de entrada: consulta de los procesos y reservas del usuario autenticado. */
public interface GetMyReservationsUseCase {

    List<ReservationProcess> findAll(String login);

    ReservationProcess findOne(String login, Long processId);
}