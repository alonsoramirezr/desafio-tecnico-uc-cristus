package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.infrastructure.web.dto.RechazosResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class RechazoController {

    private final EventoUseCase eventoUseCase;
    private final ZoneId zonaHoraria;

    public RechazoController(EventoUseCase eventoUseCase, @Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.eventoUseCase = eventoUseCase;
        this.zonaHoraria = zonaHoraria;
    }

    @Operation(summary = "Ver los eventos rechazados y sus motivos")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Rechazos en el orden en que llegaron"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/rechazos")
    public RechazosResponse listar() {
        return RechazosResponse.from(eventoUseCase.listarRechazos(), zonaHoraria);
    }
}
