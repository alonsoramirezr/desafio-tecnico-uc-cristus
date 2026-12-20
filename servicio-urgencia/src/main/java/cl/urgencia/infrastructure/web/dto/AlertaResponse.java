package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Alerta;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record AlertaResponse(
        @JsonProperty("tipo") String tipo,
        @JsonProperty("hora") OffsetDateTime hora,
        @JsonProperty("detalle") String detalle,
        @JsonProperty("paciente_ids") List<String> pacienteIds) {

    public static AlertaResponse from(Alerta alerta, ZoneId zonaHoraria) {
        return new AlertaResponse(
                alerta.tipo().name(),
                alerta.hora().atZone(zonaHoraria).toOffsetDateTime(),
                alerta.detalle(),
                alerta.pacienteIds());
    }
}
