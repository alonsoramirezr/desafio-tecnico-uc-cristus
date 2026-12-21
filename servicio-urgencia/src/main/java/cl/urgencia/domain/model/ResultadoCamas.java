package cl.urgencia.domain.model;

/** Lo que respondió camas a una llamada, o por qué no respondió (FR14, FR31 y T23). */
public enum ResultadoCamas {
    ASIGNADO,
    LIBERADO,
    /** Respondió la consulta de estado. */
    CONSULTADO,
    /** HTTP 503. */
    FALLA,
    /** No respondió dentro del tiempo máximo. */
    DEMORA,
    SIN_CONEXION,
    SIN_BOXES,
    CLAVE_LIBERADA,
    INESPERADA;

    /** Solo la falta de respuesta se reintenta de inmediato (D54). */
    public boolean reintentable() {
        return this == FALLA || this == DEMORA || this == SIN_CONEXION;
    }
}
