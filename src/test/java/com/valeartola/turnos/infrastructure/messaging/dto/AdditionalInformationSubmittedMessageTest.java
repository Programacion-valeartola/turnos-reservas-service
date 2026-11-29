package com.valeartola.turnos.infrastructure.messaging.dto;

import com.valeartola.turnos.domain.model.PhoneSubmission;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AdditionalInformationSubmittedMessageTest {

    @Test
    void elJsonCumpleElContratoV1() {
        PhoneSubmission submission = new PhoneSubmission("phone-submitted-b91e", "process-a92b47d0",
                "hold-6c0c2f41", "request-event-8a31", "+5492615551234", Instant.parse("2026-09-10T14:36:00Z"));

        JsonMapper mapper = JsonMapper.builder().build();
        JsonNode json = mapper.readTree(mapper.writeValueAsString(
                AdditionalInformationSubmittedMessage.from(submission, "proyecto-artola")));

        assertThat(json.get("eventType").asString()).isEqualTo("AdditionalInformationSubmitted");
        assertThat(json.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(json.get("groupId").asString()).isEqualTo("proyecto-artola");
        assertThat(json.get("requestEventId").asString()).isEqualTo("request-event-8a31");
        assertThat(json.get("information").get("phoneNumber").asString()).isEqualTo("+5492615551234");
    }
}