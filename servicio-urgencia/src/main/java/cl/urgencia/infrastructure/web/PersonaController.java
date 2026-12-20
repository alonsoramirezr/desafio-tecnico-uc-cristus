package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.PersonaUseCase;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import cl.urgencia.infrastructure.web.dto.RegistroPersonaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.ZoneId;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class PersonaController {

    private static final Logger log = LoggerFactory.getLogger(PersonaController.class);

    private final PersonaUseCase personaUseCase;
    private final ZoneId zonaHoraria;

    public PersonaController(PersonaUseCase personaUseCase, @Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.personaUseCase = personaUseCase;
        this.zonaHoraria = zonaHoraria;
    }

    @Operation(summary = "Ver el historial de una persona: cambios, rechazos, advertencias, escalamiento y alertas")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Entradas en el orden en que se registraron"),
        @ApiResponse(responseCode = "400", description = "Código de persona inválido"),
        @ApiResponse(responseCode = "404", description = "La persona no tiene registro"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/personas/{id}/registro")
    public ResponseEntity<?> registro(@PathVariable("id") String pacienteId) {
        return switch (personaUseCase.registro(pacienteId)) {
            case Result.Success<List<EntradaHistorial>> s ->
                ResponseEntity.ok(RegistroPersonaResponse.from(pacienteId, s.value(), zonaHoraria));
            case Result.Failure<List<EntradaHistorial>> f -> fallida(f);
        };
    }

    private static ResponseEntity<ErrorResponse> fallida(Result.Failure<List<EntradaHistorial>> failure) {
        HttpStatus status =
                failure.errorCode().equals("PERSONA_NO_ENCONTRADA") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
        log.warn("consulta=REGISTRO resultado=RECHAZADA codigo={}", failure.errorCode());
        return ResponseEntity.status(status).body(new ErrorResponse(failure.errorMessage(), failure.errorCode()));
    }
}
