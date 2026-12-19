package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.infrastructure.web.dto.EventoRequest;
import cl.urgencia.infrastructure.web.dto.EventoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class EventoController {

    private static final Logger log = LoggerFactory.getLogger(EventoController.class);

    private final EventoUseCase eventoUseCase;
    private final FechaHoraParser fechaHoraParser;

    public EventoController(EventoUseCase eventoUseCase, FechaHoraParser fechaHoraParser) {
        this.eventoUseCase = eventoUseCase;
        this.fechaHoraParser = fechaHoraParser;
    }

    @Operation(summary = "Registrar un evento")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Evento aceptado"),
        @ApiResponse(responseCode = "400", description = "El cuerpo no es un JSON"),
        @ApiResponse(responseCode = "413", description = "La petición supera los 10 KB"),
        @ApiResponse(responseCode = "422", description = "Evento rechazado, con su motivo"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @PostMapping("/eventos")
    public ResponseEntity<EventoResponse> registrar(@Valid @RequestBody EventoRequest request) {
        return switch (aplicar(request)) {
            case Result.Success<Persona> s -> aceptado(request);
            case Result.Failure<Persona> f -> rechazado(request, f);
        };
    }

    private Result<Persona> aplicar(EventoRequest request) {
        return switch (fechaHoraParser.parse(request.fechaHora())) {
            case Result.Success<Instant> s ->
                eventoUseCase.registrar(
                        request.eventId(),
                        request.pacienteId(),
                        request.tipo(),
                        s.value(),
                        request.categoria(),
                        request.box());
            case Result.Failure<Instant> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
    }

    private static ResponseEntity<EventoResponse> aceptado(EventoRequest request) {
        log.info("evento={} paciente={} resultado=ACEPTADO", request.eventId(), request.pacienteId());
        return ResponseEntity.status(HttpStatus.CREATED).body(EventoResponse.aceptado(request.eventId()));
    }

    private static ResponseEntity<EventoResponse> rechazado(EventoRequest request, Result.Failure<Persona> failure) {
        log.warn(
                "evento={} paciente={} resultado=RECHAZADO codigo={}",
                request.eventId(),
                request.pacienteId(),
                failure.errorCode());
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_CONTENT)
                .body(EventoResponse.rechazado(request.eventId(), failure.errorMessage(), failure.errorCode()));
    }
}
