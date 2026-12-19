package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Evento;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record EventoRequest(
        @JsonProperty("event_id") @NotNull @Pattern(regexp = Evento.FORMATO_CODIGO)
        String eventId,

        @JsonProperty("paciente_id") @NotNull @Pattern(regexp = Evento.FORMATO_CODIGO)
        String pacienteId,

        @JsonProperty("tipo") @NotBlank String tipo,
        @JsonProperty("fecha_hora") @NotBlank String fechaHora,
        @JsonProperty("categoria") Integer categoria,
        @JsonProperty("box") String box) {}
