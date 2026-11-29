package com.valeartola.turnos.infrastructure.web;

import com.valeartola.turnos.domain.ports.in.*;
import com.valeartola.turnos.infrastructure.web.dto.CancelReservationRequest;
import com.valeartola.turnos.infrastructure.web.dto.PhoneRequest;
import com.valeartola.turnos.infrastructure.web.dto.ReservationResponse;
import com.valeartola.turnos.infrastructure.web.dto.StartReservationRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Adaptador de entrada REST: procesos de reserva del usuario autenticado. */
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationController {

    private final StartReservationUseCase startReservation;
    private final ConfirmHoldUseCase confirmHold;
    private final SubmitPhoneUseCase submitPhone;
    private final GetMyReservationsUseCase getMyReservations;
    private final CancelReservationUseCase cancelReservation;

    /** El usuario sale del token ("sub"); el body solo trae el turno elegido. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse start(@AuthenticationPrincipal Jwt jwt,
                                     @Valid @RequestBody StartReservationRequest request) {
        return ReservationResponse.from(startReservation.start(
                jwt.getSubject(), request.professionalId(), request.date(), request.startTime()));
    }

    /** Confirmación inicial del hold. Reintentarla es seguro. */
    @PostMapping("/{id}/confirm")
    public ReservationResponse confirm(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ReservationResponse.from(confirmHold.confirm(jwt.getSubject(), id));
    }

    /** Respuesta al pedido de teléfono de la cátedra. */
    @PostMapping("/{id}/phone")
    public ReservationResponse submitPhone(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                           @Valid @RequestBody PhoneRequest request) {
        return ReservationResponse.from(submitPhone.submitPhone(jwt.getSubject(), id, request.phoneNumber()));
    }

    /** Mis reservas: solo las del usuario del token. */
    @GetMapping
    public List<ReservationResponse> findMine(@AuthenticationPrincipal Jwt jwt) {
        return getMyReservations.findAll(jwt.getSubject()).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    /** Una reserva propia (la app la consulta para ver si ya se confirmó). */
    @GetMapping("/{id}")
    public ReservationResponse findOne(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return ReservationResponse.from(getMyReservations.findOne(jwt.getSubject(), id));
    }

    /** Cancela una reserva confirmada propia. El motivo es opcional. */
    @PostMapping("/{id}/cancel")
    public ReservationResponse cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                      @Valid @RequestBody(required = false) CancelReservationRequest request) {
        String reason = request == null ? null : request.reason();
        return ReservationResponse.from(cancelReservation.cancel(jwt.getSubject(), id, reason));
    }
}