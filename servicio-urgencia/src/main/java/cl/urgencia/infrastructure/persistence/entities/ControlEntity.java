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
    private Long pausaCamasMs;
    private Instant proximoIntentoCamas;
    private boolean camasSinRespuesta;

    protected ControlEntity() {}

    public Instant getUltimaHora() {
        return ultimaHora;
    }

    public void setUltimaHora(Instant ultimaHora) {
        this.ultimaHora = ultimaHora;
    }

    public Long getPausaCamasMs() {
        return pausaCamasMs;
    }

    public void setPausaCamasMs(Long pausaCamasMs) {
        this.pausaCamasMs = pausaCamasMs;
    }

    public Instant getProximoIntentoCamas() {
        return proximoIntentoCamas;
    }

    public void setProximoIntentoCamas(Instant proximoIntentoCamas) {
        this.proximoIntentoCamas = proximoIntentoCamas;
    }

    public boolean isCamasSinRespuesta() {
        return camasSinRespuesta;
    }

    public void setCamasSinRespuesta(boolean camasSinRespuesta) {
        this.camasSinRespuesta = camasSinRespuesta;
    }
}
