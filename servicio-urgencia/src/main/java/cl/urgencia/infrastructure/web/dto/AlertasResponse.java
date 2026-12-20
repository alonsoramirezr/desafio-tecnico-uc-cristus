package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Alerta;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.ZoneId;
import java.util.List;

public record AlertasResponse(@JsonProperty("alertas") List<AlertaResponse> alertas) {

    public static AlertasResponse from(List<Alerta> alertas, ZoneId zonaHoraria) {
        return new AlertasResponse(alertas.stream()
                .map(alerta -> AlertaResponse.from(alerta, zonaHoraria))
                .toList());
    }
}
