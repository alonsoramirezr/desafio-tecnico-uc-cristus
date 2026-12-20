package cl.camas.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AsignacionResponse(
        @JsonProperty("paciente_id") String pacienteId,
        @JsonProperty("box") String box) {}
