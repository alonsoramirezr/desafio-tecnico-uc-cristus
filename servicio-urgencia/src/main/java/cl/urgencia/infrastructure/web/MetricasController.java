package cl.urgencia.infrastructure.web;

import cl.urgencia.domain.ports.in.MetricasUseCase;
import cl.urgencia.infrastructure.web.dto.MetricasResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class MetricasController {

    private final MetricasUseCase metricasUseCase;

    public MetricasController(MetricasUseCase metricasUseCase) {
        this.metricasUseCase = metricasUseCase;
    }

    @Operation(summary = "Ver las métricas de camas y de personas, calculadas desde la base")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Métricas"),
        @ApiResponse(responseCode = "500", description = "Error interno")
    })
    @GetMapping("/metricas")
    public MetricasResponse metricas() {
        return MetricasResponse.from(metricasUseCase.calcular());
    }
}
