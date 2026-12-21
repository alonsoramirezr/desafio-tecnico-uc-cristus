package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.Liberacion;
import cl.urgencia.domain.model.MotivoPendiente;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.SolicitudBox;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "solicitud_box")
public class SolicitudBoxEntity {

    @Id
    private String pacienteId;

    private String clave;

    @Enumerated(EnumType.STRING)
    private SituacionSolicitud situacion;

    private String box;

    @Enumerated(EnumType.STRING)
    private MotivoPendiente motivo;

    @Enumerated(EnumType.STRING)
    private Liberacion liberacion;

    private Instant reservadaHasta;
    private boolean alertada;
    private Instant creada;

    /** Lo asigna la base: da el orden en que se pidieron. */
    @Column(insertable = false, updatable = false)
    private Long orden;

    protected SolicitudBoxEntity() {}

    public static SolicitudBoxEntity from(SolicitudBox solicitud) {
        SolicitudBoxEntity entity = new SolicitudBoxEntity();
        entity.actualizar(solicitud);
        return entity;
    }

    public void actualizar(SolicitudBox solicitud) {
        pacienteId = solicitud.pacienteId();
        clave = solicitud.clave();
        situacion = solicitud.situacion();
        box = solicitud.box();
        motivo = solicitud.motivo();
        liberacion = solicitud.liberacion();
        reservadaHasta = solicitud.reservadaHasta();
        alertada = solicitud.alertada();
        creada = solicitud.creada();
    }

    public SolicitudBox toDomain() {
        return new SolicitudBox(
                pacienteId, clave, situacion, box, motivo, liberacion, reservadaHasta, alertada, creada);
    }
}
