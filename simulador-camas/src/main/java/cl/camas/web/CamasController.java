package cl.camas.web;

import cl.camas.servicio.ResultadoAsignacion;
import cl.camas.servicio.ResultadoLiberacion;
import cl.camas.servicio.SimuladorCamas;
import cl.camas.web.dto.AsignacionResponse;
import cl.camas.web.dto.AsignarRequest;
import cl.camas.web.dto.ErrorResponse;
import cl.camas.web.dto.EstadoResponse;
import cl.camas.web.dto.LiberacionResponse;
import cl.camas.web.dto.LiberarRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Las rutas las define el contrato entregado, por eso no llevan /api/v1 (plan.md, J13). */
@RestController
public class CamasController {

    private static final Logger log = LoggerFactory.getLogger(CamasController.class);
    private static final ErrorResponse NO_DISPONIBLE =
            new ErrorResponse("el sistema de camas no está disponible", "CAMAS_NO_DISPONIBLE");

    private final SimuladorCamas simuladorCamas;

    public CamasController(SimuladorCamas simuladorCamas) {
        this.simuladorCamas = simuladorCamas;
    }

    @Operation(summary = "Asignar un box a una persona; la misma clave devuelve el mismo box")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Box asignado"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos"),
        @ApiResponse(responseCode = "409", description = "Sin boxes libres o clave liberada"),
        @ApiResponse(responseCode = "422", description = "La clave pertenece a otra persona"),
        @ApiResponse(responseCode = "503", description = "Falla simulada; no se asignó nada")
    })
    @PostMapping("/asignar")
    public ResponseEntity<?> asignar(@Valid @RequestBody AsignarRequest request) {
        ResultadoAsignacion resultado = simuladorCamas.asignar(request.pacienteId(), request.clave());
        log.info(
                "paciente={} clave={} asignar resultado={} box={}",
                request.pacienteId(),
                request.clave(),
                resultado.tipo(),
                resultado.box());
        return switch (resultado.tipo()) {
            case ASIGNADO -> ResponseEntity.ok(new AsignacionResponse(request.pacienteId(), resultado.box()));
            case FALLA -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(NO_DISPONIBLE);
            case SIN_BOXES -> error(HttpStatus.CONFLICT, "no quedan boxes libres", "SIN_BOXES");
            case CLAVE_LIBERADA ->
                error(HttpStatus.CONFLICT, "la clave fue liberada y no puede volver a asignar", "CLAVE_LIBERADA");
            case CLAVE_DE_OTRA_PERSONA ->
                error(HttpStatus.UNPROCESSABLE_CONTENT, "la clave pertenece a otra persona", "CLAVE_DE_OTRA_PERSONA");
        };
    }

    @Operation(summary = "Liberar el box de una clave y anularla; repetirlo no tiene efecto")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Clave anulada, con el box liberado si tenía uno"),
        @ApiResponse(responseCode = "400", description = "Datos inválidos"),
        @ApiResponse(responseCode = "503", description = "Falla simulada; no se liberó nada")
    })
    @PostMapping("/liberar")
    public ResponseEntity<?> liberar(@Valid @RequestBody LiberarRequest request) {
        ResultadoLiberacion resultado = simuladorCamas.liberar(request.clave());
        log.info("clave={} liberar falla={} box={}", request.clave(), resultado.falla(), resultado.box());
        if (resultado.falla()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(NO_DISPONIBLE);
        }
        return ResponseEntity.ok(new LiberacionResponse(request.clave(), resultado.box()));
    }

    @Operation(summary = "Ver las asignaciones vigentes y cuántos boxes quedan libres")
    @ApiResponses({@ApiResponse(responseCode = "200", description = "Asignaciones en el orden en que se hicieron")})
    @GetMapping("/estado")
    public EstadoResponse estado() {
        return EstadoResponse.from(simuladorCamas.estado(), simuladorCamas.libres());
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String motivo, String codigo) {
        return ResponseEntity.status(status).body(new ErrorResponse(motivo, codigo));
    }
}
