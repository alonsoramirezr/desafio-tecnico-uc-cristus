package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Cola;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

public record ColaResponse(
        @JsonProperty("instante") OffsetDateTime instante,
        @JsonProperty("personas") List<PersonaEnColaResponse> personas) {

    public static ColaResponse from(Cola cola, ZoneId zonaHoraria) {
        OffsetDateTime instante = cola.instante() == null
                ? null
                : cola.instante().atZone(zonaHoraria).toOffsetDateTime();
        List<PersonaEnColaResponse> personas = cola.personas().stream()
                .map(persona -> PersonaEnColaResponse.from(persona, zonaHoraria))
                .toList();
        return new ColaResponse(instante, personas);
    }
}
