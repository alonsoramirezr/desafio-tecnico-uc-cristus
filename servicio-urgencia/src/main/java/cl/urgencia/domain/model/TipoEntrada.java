package cl.urgencia.domain.model;

/** Qué le ocurrió a una persona, según FR26. */
public enum TipoEntrada {
    CAMBIO_ESTADO,
    RECHAZO,
    ADVERTENCIA,
    ESCALAMIENTO,
    ALERTA,
    /** Un cambio en la solicitud de box (FR26). */
    BOX
}
