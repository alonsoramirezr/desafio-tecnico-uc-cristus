package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.ports.in.ColaUseCase;
import cl.urgencia.domain.ports.in.SolicitudUseCase;
import cl.urgencia.infrastructure.web.dto.ColaResponse;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ColaController {

    private static final Logger log = LoggerFactory.getLogger(ColaController.class);

    private final ColaUseCase colaUseCase;
    private final SolicitudUseCase solicitudUseCase;
    private final FechaHoraParser fechaHoraParser;
    private final ZoneId zonaHoraria;

    public ColaController(
            ColaUseCase colaUseCase,
            SolicitudUseCase solicitudUseCase,
            FechaHoraParser fechaHoraParser,
            @Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.colaUseCase = colaUseCase;
        this.solicitudUseCase = solicitudUseCase;
        this.fechaHoraParser = fechaHoraParser;
        this.zonaHoraria = zonaHoraria;
    }

    @Operation(summary = "Ver la cola en orden de atención")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Personas en espera"),
        @ApiResponse(responseCode = "400", description = "Instante inválido o anterior al último evento aceptado"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/cola")
    public ResponseEntity<?> consultar(@RequestParam(name = "en", required = false) String en) {
        return switch (buscar(en)) {
            case Result.Success<Cola> s -> ResponseEntity.ok(ColaResponse.from(s.value(), solicitudes(), zonaHoraria));
            case Result.Failure<Cola> f -> rechazada(f);
        };
    }

    /** Quien ya pidió box sigue en la cola, marcado con su solicitud (FR13 y D59). */
    private Map<String, SolicitudBox> solicitudes() {
        return switch (solicitudUseCase.listar(null)) {
            case Result.Success<List<SolicitudBox>> s ->
                s.value().stream().collect(Collectors.toMap(SolicitudBox::pacienteId, Function.identity()));
            case Result.Failure<List<SolicitudBox>> f -> Map.of();
        };
    }

    private Result<Cola> buscar(String en) {
        if (en == null) {
            return colaUseCase.consultar(null);
        }
        return switch (fechaHoraParser.parse(en)) {
            case Result.Success<Instant> s -> colaUseCase.consultar(s.value());
            case Result.Failure<Instant> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
    }

    private static ResponseEntity<ErrorResponse> rechazada(Result.Failure<Cola> failure) {
        log.warn("consulta=COLA resultado=RECHAZADA codigo={}", failure.errorCode());
        return ResponseEntity.badRequest().body(new ErrorResponse(failure.errorMessage(), failure.errorCode()));
    }
}
