package com.valeartola.turnos.infrastructure.startup;

import com.valeartola.turnos.domain.ports.in.RecoverPendingReservationsUseCase;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Adaptador de entrada: dispara la recuperación de procesos al iniciar el servicio
 * y luego periódicamente (por defecto, cada minuto).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "turnos.recovery.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationRecoveryScheduler {

    private final RecoverPendingReservationsUseCase recoverPendingReservations;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        recoverPendingReservations.recover(true);
    }

    @Scheduled(initialDelayString = "${turnos.recovery.interval-ms:60000}",
            fixedDelayString = "${turnos.recovery.interval-ms:60000}")
    public void checkPendingReservations() {
        recoverPendingReservations.recover(false);
    }
}