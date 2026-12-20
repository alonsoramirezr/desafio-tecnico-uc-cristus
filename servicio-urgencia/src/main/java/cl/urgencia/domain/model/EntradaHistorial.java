package cl.urgencia.domain.model;

import java.time.Instant;

/**
 * Un cambio en la historia de una persona, con su hora y motivo (FR26). {@code eventId} es el del evento que lo causó,
 * o {@code null} si lo detectó una revisión. La hora es {@code null} solo en un rechazo sin hora válida.
 */
public record EntradaHistorial(String pacienteId, Instant hora, TipoEntrada tipo, String detalle, String eventId) {}
