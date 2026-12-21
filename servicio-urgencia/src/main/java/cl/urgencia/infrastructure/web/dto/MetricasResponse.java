package cl.urgencia.infrastructure.web.dto;

import cl.urgencia.domain.model.Metricas;
import cl.urgencia.domain.model.OperacionCamas;
import com.fasterxml.jackson.annotation.JsonProperty;

public record MetricasResponse(
        @JsonProperty("asignar") OperacionResponse asignar,
        @JsonProperty("liberar") OperacionResponse liberar,
        @JsonProperty("consultar_estado") OperacionResponse consultarEstado,
        @JsonProperty("personas_pendientes") long personasPendientes,
        @JsonProperty("personas_que_excedieron_objetivo") long personasQueExcedieronObjetivo) {

    public record OperacionResponse(
            @JsonProperty("intentos") long intentos,
            @JsonProperty("reintentos") long reintentos,
            @JsonProperty("fallas") long fallas,
            @JsonProperty("demoras_excedidas") long demorasExcedidas,
            @JsonProperty("sin_boxes") long sinBoxes,
            @JsonProperty("exitosos") long exitosos) {

        static OperacionResponse from(Metricas.PorOperacion metricas) {
            return new OperacionResponse(
                    metricas.intentos(),
                    metricas.reintentos(),
                    metricas.fallas(),
                    metricas.demorasExcedidas(),
                    metricas.sinBoxes(),
                    metricas.exitosos());
        }
    }

    public static MetricasResponse from(Metricas metricas) {
        return new MetricasResponse(
                OperacionResponse.from(metricas.porOperacion().get(OperacionCamas.ASIGNAR)),
                OperacionResponse.from(metricas.porOperacion().get(OperacionCamas.LIBERAR)),
                OperacionResponse.from(metricas.porOperacion().get(OperacionCamas.ESTADO)),
                metricas.personasPendientes(),
                metricas.personasQueExcedieronObjetivo());
    }
}
