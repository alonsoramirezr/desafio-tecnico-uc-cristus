package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.SolicitudBox;
import com.fasterxml.jackson.annotation.JsonProperty;

/** {@code motivo} solo si quedó pendiente; {@code liberacion} solo si hay algo que liberar en camas. */
public record SolicitudBoxResponse(
        @JsonProperty("paciente_id") String pacienteId,
        @JsonProperty("situacion") String situacion,
        @JsonProperty("box") String box,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("liberacion") String liberacion) {

    public static SolicitudBoxResponse from(SolicitudBox solicitud) {
        return new SolicitudBoxResponse(
                solicitud.pacienteId(),
                solicitud.situacion().name(),
                solicitud.box(),
                solicitud.motivo() == null ? null : solicitud.motivo().name(),
                solicitud.liberacion() == null ? null : solicitud.liberacion().name());
    }
}
