package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.SolicitudBox;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record AsignacionesResponse(
        @JsonProperty("solicitudes") List<SolicitudBoxResponse> solicitudes) {

    public static AsignacionesResponse from(List<SolicitudBox> solicitudes) {
        return new AsignacionesResponse(
                solicitudes.stream().map(SolicitudBoxResponse::from).toList());
    }
}
