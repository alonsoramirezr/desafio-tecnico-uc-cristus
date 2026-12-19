package cl.urgencia.infrastructure.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventoResponse(
        @JsonProperty("event_id") String eventId,
        @JsonProperty("resultado") String resultado,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("codigo") String codigo) {

    public static EventoResponse aceptado(String eventId) {
        return new EventoResponse(eventId, "aceptado", null, null);
    }

    public static EventoResponse rechazado(String eventId, String motivo, String codigo) {
        return new EventoResponse(eventId, "rechazado", motivo, codigo);
    }
}
