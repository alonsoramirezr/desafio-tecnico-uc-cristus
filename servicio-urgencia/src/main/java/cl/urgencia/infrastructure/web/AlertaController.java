package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.AlertaUseCase;
import cl.urgencia.infrastructure.web.dto.AlertasResponse;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.ZoneId;
import java.util.List;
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
public class AlertaController {

    private static final Logger log = LoggerFactory.getLogger(AlertaController.class);

    private final AlertaUseCase alertaUseCase;
    private final ZoneId zonaHoraria;

    public AlertaController(AlertaUseCase alertaUseCase, @Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.alertaUseCase = alertaUseCase;
        this.zonaHoraria = zonaHoraria;
    }

    @Operation(summary = "Ver las alertas emitidas, con filtro opcional por tipo")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Alertas de la más antigua a la más reciente"),
        @ApiResponse(responseCode = "400", description = "Tipo de alerta inexistente"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/alertas")
    public ResponseEntity<?> listar(@RequestParam(name = "tipo", required = false) String tipo) {
        return switch (alertaUseCase.listar(tipo)) {
            case Result.Success<List<Alerta>> s -> ResponseEntity.ok(AlertasResponse.from(s.value(), zonaHoraria));
            case Result.Failure<List<Alerta>> f -> rechazada(f);
        };
    }

    private static ResponseEntity<ErrorResponse> rechazada(Result.Failure<List<Alerta>> failure) {
        log.warn("consulta=ALERTAS resultado=RECHAZADA codigo={}", failure.errorCode());
        return ResponseEntity.badRequest().body(new ErrorResponse(failure.errorMessage(), failure.errorCode()));
    }
}
