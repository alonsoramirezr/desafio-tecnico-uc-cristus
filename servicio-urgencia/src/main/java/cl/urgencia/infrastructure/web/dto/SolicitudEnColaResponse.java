package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.SolicitudBox;
import com.fasterxml.jackson.annotation.JsonProperty;

/** La marca de la cola para quien ya pidió box (FR13 y D59). */
public record SolicitudEnColaResponse(
        @JsonProperty("situacion") String situacion,
        @JsonProperty("box") String box) {

    public static SolicitudEnColaResponse from(SolicitudBox solicitud) {
        return new SolicitudEnColaResponse(solicitud.situacion().name(), solicitud.box());
    }
}
