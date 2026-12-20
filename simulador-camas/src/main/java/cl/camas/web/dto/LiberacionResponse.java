package cl.camas.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** El box liberado, o {@code null} si la clave no tenía uno: igual queda anulada (D50). */
public record LiberacionResponse(
        @JsonProperty("clave") String clave,
        @JsonProperty("box") String box) {}
