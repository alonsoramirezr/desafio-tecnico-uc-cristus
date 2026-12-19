package cl.urgencia.infrastructure.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ErrorResponse(
        @JsonProperty("motivo") String motivo,
        @JsonProperty("codigo") String codigo) {}
