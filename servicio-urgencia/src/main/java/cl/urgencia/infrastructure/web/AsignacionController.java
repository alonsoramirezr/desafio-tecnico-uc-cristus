package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.model.PedidoBox;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.ports.in.SolicitudUseCase;
import cl.urgencia.infrastructure.web.dto.AsignacionesResponse;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import cl.urgencia.infrastructure.web.dto.NoEsLaSiguienteResponse;
import cl.urgencia.infrastructure.web.dto.PedirBoxRequest;
import cl.urgencia.infrastructure.web.dto.SolicitudBoxResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AsignacionController {

    private static final Logger log = LoggerFactory.getLogger(AsignacionController.class);

    private final SolicitudUseCase solicitudUseCase;

    public AsignacionController(SolicitudUseCase solicitudUseCase) {
        this.solicitudUseCase = solicitudUseCase;
    }

    @Operation(summary = "Pedir box para la siguiente persona de la cola")
    @ApiResponses({
        @ApiResponse(responseCode = "202", description = "Solicitud creada; camas se llama en segundo plano"),
        @ApiResponse(responseCode = "200", description = "La persona ya tenía solicitud: se devuelve la misma"),
        @ApiResponse(responseCode = "400", description = "Código de persona inválido o JSON inválido"),
        @ApiResponse(responseCode = "409", description = "No es la siguiente; indica quién sigue"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @PostMapping("/asignaciones")
    public ResponseEntity<?> pedir(@RequestBody PedirBoxRequest request) {
        return switch (solicitudUseCase.pedir(request.pacienteId())) {
            case PedidoBox.Creada creada -> {
                log.info("paciente={} solicitud=CREADA", creada.solicitud().pacienteId());
                yield ResponseEntity.accepted().body(SolicitudBoxResponse.from(creada.solicitud()));
            }
            case PedidoBox.Existente existente -> ResponseEntity.ok(SolicitudBoxResponse.from(existente.solicitud()));
            case PedidoBox.NoEsLaSiguiente noEs -> {
                log.warn("paciente={} solicitud=RECHAZADA codigo=NO_ES_LA_SIGUIENTE", request.pacienteId());
                String motivo = noEs.siguiente() == null
                        ? "no hay personas en la cola sin solicitud de box"
                        : "la siguiente persona es " + noEs.siguiente();
                yield ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(new NoEsLaSiguienteResponse(motivo, "NO_ES_LA_SIGUIENTE", noEs.siguiente()));
            }
            case PedidoBox.Invalido invalido -> {
                log.warn("solicitud=RECHAZADA codigo={}", invalido.codigo());
                yield ResponseEntity.badRequest().body(new ErrorResponse(invalido.motivo(), invalido.codigo()));
            }
        };
    }

    @Operation(summary = "Ver las solicitudes de box, con filtro opcional por situación")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Solicitudes en el orden en que se pidieron"),
        @ApiResponse(responseCode = "400", description = "Situación desconocida"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/asignaciones")
    public ResponseEntity<?> listar(@RequestParam(name = "situacion", required = false) String situacion) {
        return switch (solicitudUseCase.listar(situacion)) {
            case Result.Success<List<SolicitudBox>> s -> ResponseEntity.ok(AsignacionesResponse.from(s.value()));
            case Result.Failure<List<SolicitudBox>> f -> {
                log.warn("consulta=ASIGNACIONES resultado=RECHAZADA codigo={}", f.errorCode());
                yield ResponseEntity.badRequest().body(new ErrorResponse(f.errorMessage(), f.errorCode()));
            }
        };
    }
}
