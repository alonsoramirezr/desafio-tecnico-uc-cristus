package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.EntradaHistorial;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.ZoneId;
import java.util.List;

public record RegistroPersonaResponse(
        @JsonProperty("paciente_id") String pacienteId,
        @JsonProperty("entradas") List<EntradaHistorialResponse> entradas) {

    public static RegistroPersonaResponse from(
            String pacienteId, List<EntradaHistorial> historial, ZoneId zonaHoraria) {
        List<EntradaHistorialResponse> entradas = historial.stream()
                .map(entrada -> EntradaHistorialResponse.from(entrada, zonaHoraria))
                .toList();
        return new RegistroPersonaResponse(pacienteId, entradas);
    }
}
