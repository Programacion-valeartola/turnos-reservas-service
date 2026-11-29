package com.valeartola.turnos.domain.model;

import java.time.Instant;

/** Respuesta a un AdditionalInformationRequested: el teléfono informado por el usuario. */
public record PhoneSubmission(
        String eventId,
        String reservationProcessId,
        String holdId,
        String requestEventId,
        String phoneNumber,
        Instant occurredAt
) {
}