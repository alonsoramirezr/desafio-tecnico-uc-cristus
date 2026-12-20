package cl.urgencia.infrastructure.persistence.entities;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** La fila única que ordena el procesamiento (C4). */
@Entity
@Table(name = "control")
public class ControlEntity {

    public static final short ID = 1;

    @Id
    private Short id;

    private Instant ultimaHora;

    protected ControlEntity() {}

    public Instant getUltimaHora() {
        return ultimaHora;
    }

    public void setUltimaHora(Instant ultimaHora) {
        this.ultimaHora = ultimaHora;
    }
}
