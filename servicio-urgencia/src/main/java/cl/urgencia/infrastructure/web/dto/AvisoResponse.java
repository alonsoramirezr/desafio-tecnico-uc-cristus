package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Aviso;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record AvisoResponse(
        @JsonProperty("tipo") String tipo,
        @JsonProperty("hora") OffsetDateTime hora,
        @JsonProperty("detalle") String detalle,
        @JsonProperty("paciente_ids") List<String> pacienteIds) {

    public static AvisoResponse from(Aviso aviso, ZoneId zonaHoraria) {
        return new AvisoResponse(
                aviso.tipo(),
                aviso.hora().atZone(zonaHoraria).toOffsetDateTime(),
                aviso.detalle(),
                aviso.pacienteIds());
    }
}
