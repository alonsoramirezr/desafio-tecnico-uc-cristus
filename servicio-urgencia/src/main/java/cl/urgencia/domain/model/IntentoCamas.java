package cl.urgencia.domain.model;

import java.time.Instant;

/** Una llamada a camas, para las métricas y el log (FR27, FR38 y D62). {@code numero} va de 1 a 3 en cada serie. */
public record IntentoCamas(
        Instant hora,
        OperacionCamas operacion,
        String pacienteId,
        String clave,
        int numero,
        ResultadoCamas resultado,
        long ms) {}
