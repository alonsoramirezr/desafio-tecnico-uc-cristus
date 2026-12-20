package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.infrastructure.web.dto.EventoRequest;
import cl.urgencia.infrastructure.web.dto.EventoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.Comparator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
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
        @ApiResponse(responseCode = "200", description = "Evento duplicado, con su resultado original"),
        @ApiResponse(responseCode = "201", description = "Evento aceptado, con advertencias si el box estaba ocupado"),
        @ApiResponse(responseCode = "400", description = "El cuerpo no es un JSON"),
        @ApiResponse(responseCode = "413", description = "La petición supera los 10 KB"),
        @ApiResponse(responseCode = "422", description = "Evento rechazado, con su motivo"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @PostMapping("/eventos")
    public ResponseEntity<EventoResponse> registrar(@Valid @RequestBody EventoRequest request, BindingResult errores) {
        Registro registro = procesar(request, errores);
        registrarEnLog(registro);
        return ResponseEntity.status(estadoHttp(registro)).body(EventoResponse.from(registro));
    }

    private Registro procesar(EventoRequest request, BindingResult errores) {
        Result<Instant> fechaHora = errores.hasFieldErrors("fechaHora")
                ? Result.fail("fecha_hora es obligatoria", "DATO_INVALIDO")
                : fechaHoraParser.parse(request.fechaHora());
        EventoRecibido evento = toEventoRecibido(request, errores, fechaHora);
        if (errores.hasErrors()) {
            return eventoUseCase.rechazar(evento, primerMotivo(errores), "DATO_INVALIDO");
        }
        return switch (fechaHora) {
            case Result.Success<Instant> s -> eventoUseCase.registrar(evento);
            case Result.Failure<Instant> f -> eventoUseCase.rechazar(evento, f.errorMessage(), f.errorCode());
        };
    }

    /** Deja en {@code null} los datos inválidos, para no repetirlos en las respuestas ni en el log. */
    private static EventoRecibido toEventoRecibido(
            EventoRequest request, BindingResult errores, Result<Instant> fechaHora) {
        return new EventoRecibido(
                errores.hasFieldErrors("eventId") ? null : request.eventId(),
                errores.hasFieldErrors("pacienteId") ? null : request.pacienteId(),
                errores.hasFieldErrors("tipo") ? null : request.tipo(),
                fechaHora instanceof Result.Success<Instant>(Instant hora) ? hora : null,
                request.categoria(),
                request.box());
    }

    private static String primerMotivo(BindingResult errores) {
        return errores.getFieldErrors().stream()
                .min(Comparator.comparing(FieldError::getField))
                .orElseThrow()
                .getDefaultMessage();
    }

    private static HttpStatus estadoHttp(Registro registro) {
        if (registro.duplicado()) {
            return HttpStatus.OK;
        }
        return registro.registrado().aceptado() ? HttpStatus.CREATED : HttpStatus.UNPROCESSABLE_CONTENT;
    }

    private static void registrarEnLog(Registro registro) {
        EventoRecibido evento = registro.registrado().evento();
        String codigo = registro.registrado().codigo();
        if (registro.duplicado()) {
            log.info(
                    "evento={} paciente={} resultado=DUPLICADO original={}",
                    evento.eventId(),
                    evento.pacienteId(),
                    codigo == null ? "ACEPTADO" : codigo);
        } else if (codigo == null) {
            log.info("evento={} paciente={} resultado=ACEPTADO", evento.eventId(), evento.pacienteId());
        } else {
            log.warn(
                    "evento={} paciente={} resultado=RECHAZADO codigo={}",
                    evento.eventId(),
                    evento.pacienteId(),
                    codigo);
        }
        for (String advertencia : registro.advertencias()) {
            log.warn(
                    "evento={} paciente={} advertencia=BOX_OCUPADO detalle=\"{}\"",
                    evento.eventId(),
                    evento.pacienteId(),
                    advertencia);
        }
        for (Alerta alerta : registro.alertas()) {
            log.warn(
                    "alerta={} evento={} personas={} hora={}",
                    alerta.tipo(),
                    evento.eventId(),
                    alerta.pacienteIds(),
                    alerta.hora());
        }
    }
}
