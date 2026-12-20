package cl.camas.web.dto;

import cl.camas.servicio.Asignacion;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record EstadoResponse(
        @JsonProperty("asignaciones") List<AsignacionEstado> asignaciones,
        @JsonProperty("libres") int libres) {

    public record AsignacionEstado(
            @JsonProperty("paciente_id") String pacienteId,
            @JsonProperty("box") String box,
            @JsonProperty("clave") String clave) {}

    public static EstadoResponse from(List<Asignacion> asignaciones, int libres) {
        List<AsignacionEstado> vigentes = asignaciones.stream()
                .map(asignacion -> new AsignacionEstado(asignacion.pacienteId(), asignacion.box(), asignacion.clave()))
                .toList();
        return new EstadoResponse(vigentes, libres);
    }
}
