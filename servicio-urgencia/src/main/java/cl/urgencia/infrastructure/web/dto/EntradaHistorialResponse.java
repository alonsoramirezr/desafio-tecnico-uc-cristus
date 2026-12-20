package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.EntradaHistorial;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public record EntradaHistorialResponse(
        @JsonProperty("hora") OffsetDateTime hora,
        @JsonProperty("tipo") String tipo,
        @JsonProperty("detalle") String detalle,
        @JsonProperty("event_id") String eventId) {

    /** La hora falta solo en un rechazo sin hora válida. */
    public static EntradaHistorialResponse from(EntradaHistorial entrada, ZoneId zonaHoraria) {
        OffsetDateTime hora = entrada.hora() == null
                ? null
                : entrada.hora().atZone(zonaHoraria).toOffsetDateTime();
        return new EntradaHistorialResponse(hora, entrada.tipo().name(), entrada.detalle(), entrada.eventId());
    }
}
