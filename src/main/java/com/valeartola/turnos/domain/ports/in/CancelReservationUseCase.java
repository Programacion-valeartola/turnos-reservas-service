package com.valeartola.turnos.domain.ports.in;

import com.valeartola.turnos.domain.model.ReservationProcess;

/** Puerto de entrada: cancelar una reserva confirmada propia. */
public interface CancelReservationUseCase {

    ReservationProcess cancel(String login, Long processId, String reason);
}