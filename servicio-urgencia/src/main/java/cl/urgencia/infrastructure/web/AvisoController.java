package cl.urgencia.infrastructure.web;

import cl.urgencia.infrastructure.avisos.AvisosEnVivo;
import cl.urgencia.infrastructure.web.dto.ErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AvisoController {

    private static final Logger log = LoggerFactory.getLogger(AvisoController.class);
    private static final String FORMATO_ID = "[0-9]{1,18}";

    private final AvisosEnVivo avisosEnVivo;

    public AvisoController(AvisosEnVivo avisosEnVivo) {
        this.avisosEnVivo = avisosEnVivo;
    }

    @Operation(summary = "Recibir en vivo cada aviso nuevo; con Last-Event-ID se reciben también los perdidos")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Conexión abierta (Server-Sent Events)"),
        @ApiResponse(responseCode = "400", description = "Last-Event-ID inválido"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping(value = "/avisos/en-vivo", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<?> enVivo(@RequestHeader(name = "Last-Event-ID", required = false) String ultimoRecibido) {
        if (ultimoRecibido == null) {
            return ResponseEntity.ok(avisosEnVivo.conectar(null));
        }
        if (!ultimoRecibido.matches(FORMATO_ID)) {
            log.warn("consulta=AVISOS resultado=RECHAZADA codigo=LAST_EVENT_ID_INVALIDO");
            return ResponseEntity.badRequest()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ErrorResponse(
                            "Last-Event-ID debe ser el número del último aviso recibido", "LAST_EVENT_ID_INVALIDO"));
        }
        return ResponseEntity.ok(avisosEnVivo.conectar(Long.parseLong(ultimoRecibido)));
    }
}
