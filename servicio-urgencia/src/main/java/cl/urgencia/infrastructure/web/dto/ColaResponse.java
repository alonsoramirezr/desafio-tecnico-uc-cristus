package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.SolicitudBox;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

public record ColaResponse(
        @JsonProperty("instante") OffsetDateTime instante,
        @JsonProperty("personas") List<PersonaEnColaResponse> personas) {

    public static ColaResponse from(Cola cola, Map<String, SolicitudBox> solicitudes, ZoneId zonaHoraria) {
        OffsetDateTime instante = cola.instante() == null
                ? null
                : cola.instante().atZone(zonaHoraria).toOffsetDateTime();
        List<PersonaEnColaResponse> personas = cola.personas().stream()
                .map(persona -> PersonaEnColaResponse.from(
                        persona, solicitudes.get(persona.persona().pacienteId()), zonaHoraria))
                .toList();
        return new ColaResponse(instante, personas);
    }
}
