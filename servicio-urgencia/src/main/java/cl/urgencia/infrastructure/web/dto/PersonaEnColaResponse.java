package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Escalamiento;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.PersonaEnCola;
import cl.urgencia.domain.model.SolicitudBox;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;

public record PersonaEnColaResponse(
        @JsonProperty("paciente_id") String pacienteId,
        @JsonProperty("categoria_original") int categoriaOriginal,
        @JsonProperty("categoria_efectiva") int categoriaEfectiva,
        @JsonProperty("escalada") boolean escalada,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("hora_llegada") OffsetDateTime horaLlegada,
        @JsonProperty("hora_triage") OffsetDateTime horaTriage,
        @JsonProperty("espera_min") long esperaMin,
        @JsonProperty("excedio_objetivo") boolean excedioObjetivo,
        @JsonProperty("solicitud_box") SolicitudEnColaResponse solicitudBox) {

    /** {@code solicitud} es {@code null} si la persona no ha pedido box. */
    public static PersonaEnColaResponse from(PersonaEnCola personaEnCola, SolicitudBox solicitud, ZoneId zonaHoraria) {
        Persona persona = personaEnCola.persona();
        return new PersonaEnColaResponse(
                persona.pacienteId(),
                persona.categoria().numero(),
                personaEnCola.categoriaEfectiva().numero(),
                personaEnCola.escalamiento().isPresent(),
                personaEnCola.escalamiento().map(Escalamiento::motivo).orElse(null),
                persona.horaLlegada().atZone(zonaHoraria).toOffsetDateTime(),
                persona.horaTriage().atZone(zonaHoraria).toOffsetDateTime(),
                personaEnCola.esperaMin(),
                personaEnCola.excedioObjetivo(),
                solicitud == null ? null : SolicitudEnColaResponse.from(solicitud));
    }
}
