package com.valeartola.turnos.infrastructure.messaging;

import com.valeartola.turnos.domain.exception.MessagingUnavailableException;
import com.valeartola.turnos.domain.model.PhoneSubmission;
import com.valeartola.turnos.domain.ports.out.PhoneSubmissionPublisher;
import com.valeartola.turnos.infrastructure.messaging.dto.AdditionalInformationSubmittedMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.concurrent.TimeUnit;

/**
 * Adaptador de salida: publica AdditionalInformationSubmitted en el topic de teléfono.
 * Message key = reservationProcessId, para conservar el orden de un mismo proceso.
 */
@Slf4j
@Component
public class KafkaPhoneSubmissionPublisher implements PhoneSubmissionPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final JsonMapper jsonMapper;
    private final String topic;
    private final String groupId;

    public KafkaPhoneSubmissionPublisher(KafkaTemplate<String, String> kafkaTemplate,
                                         JsonMapper jsonMapper,
                                         @Value("${turnos.kafka.phone-topic}") String topic,
                                         @Value("${turnos.catedra.group-id}") String groupId) {
        this.kafkaTemplate = kafkaTemplate;
        this.jsonMapper = jsonMapper;
        this.topic = topic;
        this.groupId = groupId;
    }

    @Override
    public void publish(PhoneSubmission submission) {
        String json = jsonMapper.writeValueAsString(AdditionalInformationSubmittedMessage.from(submission, groupId));
        try {
            // Se espera la confirmación del broker: si no llega, no se cambia el estado local
            kafkaTemplate.send(topic, submission.reservationProcessId(), json).get(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MessagingUnavailableException("Se interrumpió el envío del teléfono", e);
        } catch (Exception e) {
            log.warn("No se pudo publicar el teléfono del proceso {}: {}",
                    submission.reservationProcessId(), e.getMessage());
            throw new MessagingUnavailableException("No se pudo enviar el teléfono a la cátedra", e);
        }
    }
}