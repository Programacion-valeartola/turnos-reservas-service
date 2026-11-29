package com.valeartola.turnos.infrastructure.web.dto;

import jakarta.validation.constraints.NotBlank;

public record PhoneRequest(@NotBlank String phoneNumber) {
}