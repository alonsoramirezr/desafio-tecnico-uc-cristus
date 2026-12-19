package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/** Un dato inválido o ausente se muestra como {@code null}. */
public record RechazoResponse(
        @JsonProperty("event_id") String eventId,
        @JsonProperty("paciente_id") String pacienteId,
        @JsonProperty("tipo") String tipo,
        @JsonProperty("fecha_hora") OffsetDateTime fechaHora,
        @JsonProperty("motivo") String motivo,
        @JsonProperty("codigo") String codigo) {

    public static RechazoResponse from(EventoRegistrado rechazado, ZoneId zonaHoraria) {
        EventoRecibido evento = rechazado.evento();
        return new RechazoResponse(
                evento.eventId(),
                evento.pacienteId(),
                Evento.esTipoConocido(evento.tipo()) ? evento.tipo() : null,
                evento.fechaHora() == null
                        ? null
                        : evento.fechaHora().atZone(zonaHoraria).toOffsetDateTime(),
                rechazado.motivo(),
                rechazado.codigo());
    }
}
