package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Registro;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record EventoResponse(
        @JsonProperty("event_id") String eventId,
        @JsonProperty("resultado") String resultado,
        @JsonProperty("resultado_original") String resultadoOriginal,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("codigo") String codigo,
        @JsonProperty("advertencias") List<String> advertencias) {

    public static EventoResponse from(Registro registro) {
        EventoRegistrado registrado = registro.registrado();
        String resultado = registrado.aceptado() ? "aceptado" : "rechazado";
        return new EventoResponse(
                registrado.evento().eventId(),
                registro.duplicado() ? "duplicado" : resultado,
                registro.duplicado() ? resultado : null,
                registrado.motivo(),
                registrado.codigo(),
                registro.advertencias().isEmpty() ? null : registro.advertencias()); // solo si las hay (FR6)
    }
}
