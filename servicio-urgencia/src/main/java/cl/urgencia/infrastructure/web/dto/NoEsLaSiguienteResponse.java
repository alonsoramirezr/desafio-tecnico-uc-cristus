package cl.urgencia.infrastructure.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** {@code siguiente} es {@code null} si no queda nadie en la cola sin solicitud. */
public record NoEsLaSiguienteResponse(
        @JsonProperty("motivo") String motivo,
        @JsonProperty("codigo") String codigo,
        @JsonProperty("siguiente") String siguiente) {}
