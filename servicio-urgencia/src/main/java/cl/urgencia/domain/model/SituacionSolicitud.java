package cl.urgencia.domain.model;

/** En qué va la solicitud de box de una persona (FR13, FR17 y FR30). */
public enum SituacionSolicitud {
    /** Pedida, sin intentos todavía. */
    SOLICITADA,
    /** Un procesador la reservó y está llamando a camas. */
    EN_CURSO,
    ASIGNADA,
    /** Sin box por ahora; se reintenta con la pausa compartida (FR18). */
    PENDIENTE,
    /** La atención comenzó antes de recibir box (FR30). */
    CANCELADA
}
