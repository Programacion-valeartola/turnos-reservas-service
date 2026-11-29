package com.valeartola.turnos.infrastructure.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MissingServletRequestParameterException;

import static org.assertj.core.api.Assertions.assertThat;

class ApiExceptionHandlerTest {

    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void unErrorInesperadoNoExponeDetallesInternos() {
        ProblemDetail problem = handler.handleUnexpected(
                new IllegalStateException("password=secreta en jdbc:postgresql://..."));

        assertThat(problem.getStatus()).isEqualTo(500);
        assertThat(problem.getProperties()).containsEntry("code", "INTERNAL_ERROR");
        assertThat(problem.getDetail()).doesNotContain("secreta").doesNotContain("jdbc");
    }

    @Test
    void unParametroFaltanteDevuelve400ConCode() {
        ProblemDetail problem = handler.handleBadParameter(
                new MissingServletRequestParameterException("date", "LocalDate"));

        assertThat(problem.getStatus()).isEqualTo(400);
        assertThat(problem.getProperties()).containsEntry("code", "VALIDATION_ERROR");
    }
}