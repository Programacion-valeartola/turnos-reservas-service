package com.valeartola.turnos.domain.ports.in;

/** Puerto de entrada: recuperar procesos de reserva pendientes, vencidos o interrumpidos. */
public interface RecoverPendingReservationsUseCase {

    /**
     * @param onStartup true al iniciar el servicio: además cierra los procesos interrumpidos en CREATED
     * @return cantidad de procesos actualizados
     */
    int recover(boolean onStartup);
}