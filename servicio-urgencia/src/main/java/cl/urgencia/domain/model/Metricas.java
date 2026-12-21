package cl.urgencia.domain.model;

import java.util.Map;

/**
 * Métricas de camas por operación y de personas (FR27 y D62). Fallas son 503 y falta de conexión; demoras excedidas, las
 * llamadas que superaron el tiempo máximo; reintentos, las llamadas después de la primera de cada serie.
 */
public record Metricas(
        Map<OperacionCamas, PorOperacion> porOperacion, long personasPendientes, long personasQueExcedieronObjetivo) {

    public record PorOperacion(
            long intentos, long reintentos, long fallas, long demorasExcedidas, long sinBoxes, long exitosos) {}
}
