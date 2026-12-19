package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Evento;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record EventoRequest(
        @JsonProperty("event_id")
        @NotNull(message = "event_id es obligatorio")
        @Pattern(regexp = Evento.FORMATO_CODIGO, message = "event_id debe tener de 1 a 50 letras, números o guiones")
        String eventId,

        @JsonProperty("paciente_id")
        @NotNull(message = "paciente_id es obligatorio")
        @Pattern(regexp = Evento.FORMATO_CODIGO, message = "paciente_id debe tener de 1 a 50 letras, números o guiones")
        String pacienteId,

        @JsonProperty("tipo") @NotBlank(message = "tipo es obligatorio")
        String tipo,

        @JsonProperty("fecha_hora") @NotBlank(message = "fecha_hora es obligatoria")
        String fechaHora,

        @JsonProperty("categoria") Integer categoria,

        @JsonProperty("box") String box) {}
