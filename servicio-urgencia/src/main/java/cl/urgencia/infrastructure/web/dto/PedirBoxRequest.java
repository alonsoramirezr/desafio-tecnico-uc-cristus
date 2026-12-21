package cl.urgencia.infrastructure.web.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record PedirBoxRequest(@JsonProperty("paciente_id") String pacienteId) {}
