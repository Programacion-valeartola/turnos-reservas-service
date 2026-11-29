package com.valeartola.turnos.domain.ports.in;

import com.valeartola.turnos.domain.model.ReservationProcess;

/** Puerto de entrada: el usuario informa el teléfono pedido por la cátedra. */
public interface SubmitPhoneUseCase {

    ReservationProcess submitPhone(String login, Long processId, String phoneNumber);
}