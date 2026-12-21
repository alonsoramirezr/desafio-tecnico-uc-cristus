package cl.urgencia.domain.model;

/** Lo que falta hacer con el box o la clave de una solicitud en camas (FR20, FR30 y D60). */
public enum Liberacion {
    /** Hay que consultar a camas si alcanzó a asignar un box con la clave. */
    VERIFICAR,
    /** Hay que liberar la clave en camas: libera su box, si tiene, y la anula. */
    POR_LIBERAR,
    LIBERADA
}
