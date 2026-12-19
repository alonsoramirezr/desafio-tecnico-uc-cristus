package cl.urgencia.domain.model;

/** Un evento y en qué terminó. El motivo y el código son {@code null} si se aceptó. */
public record EventoRegistrado(EventoRecibido evento, String motivo, String codigo) {

    public boolean aceptado() {
        return codigo == null;
    }
}
