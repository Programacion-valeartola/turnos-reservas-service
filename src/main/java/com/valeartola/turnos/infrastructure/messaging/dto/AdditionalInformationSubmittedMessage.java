package com.valeartola.turnos.infrastructure.messaging.dto;

import com.valeartola.turnos.domain.model.PhoneSubmission;

import java.time.Instant;

/** Evento AdditionalInformationSubmitted, contrato v1 de la cátedra. */
public record AdditionalInformationSubmittedMessage(
        String eventId,
        String eventType,
        String groupId,
        String reservationProcessId,
        String holdId,
        String requestEventId,
        Information information,
        Instant occurredAt,
        int schemaVersion
) {
    public static final String EVENT_TYPE = "AdditionalInformationSubmitted";
    public static final int SCHEMA_VERSION = 1;

    public record Information(String phoneNumber) {
    }

    public static AdditionalInformationSubmittedMessage from(PhoneSubmission submission, String groupId) {
        return new AdditionalInformationSubmittedMessage(
                submission.eventId(),
                EVENT_TYPE,
                groupId,
                submission.reservationProcessId(),
                submission.holdId(),
                submission.requestEventId(),
                new Information(submission.phoneNumber()),
                submission.occurredAt(),
                SCHEMA_VERSION);
    }
}