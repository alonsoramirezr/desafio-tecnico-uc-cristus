package cl.urgencia.domain.model;

import java.time.Instant;

/** Una persona en la urgencia. No cambia: cada transición crea una nueva. */
public record Persona(String pacienteId, Estado estado, Instant llegada) {}
