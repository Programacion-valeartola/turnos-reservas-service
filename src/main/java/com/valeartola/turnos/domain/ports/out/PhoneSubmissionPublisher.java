package com.valeartola.turnos.domain.ports.out;

import com.valeartola.turnos.domain.model.PhoneSubmission;

/** Puerto de salida: publica el teléfono hacia la cátedra. */
public interface PhoneSubmissionPublisher {

    void publish(PhoneSubmission submission);
}
