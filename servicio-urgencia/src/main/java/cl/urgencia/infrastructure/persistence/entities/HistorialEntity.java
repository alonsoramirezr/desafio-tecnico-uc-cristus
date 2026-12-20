package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.TipoEntrada;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "historial")
public class HistorialEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String pacienteId;
    private Instant hora;

    @Enumerated(EnumType.STRING)
    private TipoEntrada tipo;

    private String detalle;
    private String eventId;

    protected HistorialEntity() {}

    public static HistorialEntity from(EntradaHistorial entrada) {
        HistorialEntity entity = new HistorialEntity();
        entity.pacienteId = entrada.pacienteId();
        entity.hora = entrada.hora();
        entity.tipo = entrada.tipo();
        entity.detalle = entrada.detalle();
        entity.eventId = entrada.eventId();
        return entity;
    }

    public EntradaHistorial toDomain() {
        return new EntradaHistorial(pacienteId, hora, tipo, detalle, eventId);
    }
}
