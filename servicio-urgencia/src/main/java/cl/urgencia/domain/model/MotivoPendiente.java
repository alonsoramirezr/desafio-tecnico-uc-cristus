package cl.urgencia.domain.model;

/** Por qué una persona quedó pendiente de box. Sin boxes es distinto de no responder (FR31 y D14). */
public enum MotivoPendiente {
    NO_RESPONDE("camas no responde"),
    SIN_BOXES("no hay boxes libres"),
    RESPUESTA_INESPERADA("camas dio una respuesta inesperada");

    private final String descripcion;

    MotivoPendiente(String descripcion) {
        this.descripcion = descripcion;
    }

    public String descripcion() {
        return descripcion;
    }
}
