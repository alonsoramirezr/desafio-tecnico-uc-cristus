package cl.urgencia.domain.model;

import java.time.Instant;

/**
 * Los datos de un evento tal como llegó, antes de saber si es válido. Dos iguales son el mismo evento repetido (FR3).
 *
 * <p>Un dato que falta, o que no cumple el formato básico, es {@code null}.
 */
public record EventoRecibido(
        String eventId, String pacienteId, String tipo, Instant fechaHora, Integer categoria, String box) {}
