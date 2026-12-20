package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "evento")
public class EventoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long orden;

    private String eventId;
    private String pacienteId;
    private String tipo;
    private Instant fechaHora;
    private Integer categoria;
    private String box;
    private String motivo;
    private String codigo;

    protected EventoEntity() {}

    public static EventoEntity from(EventoRegistrado registrado) {
        EventoRecibido evento = registrado.evento();
        EventoEntity entity = new EventoEntity();
        entity.eventId = evento.eventId();
        entity.pacienteId = evento.pacienteId();
        entity.tipo = evento.tipo();
        entity.fechaHora = evento.fechaHora();
        entity.categoria = evento.categoria();
        entity.box = evento.box();
        entity.motivo = registrado.motivo();
        entity.codigo = registrado.codigo();
        return entity;
    }

    public EventoRegistrado toDomain() {
        return new EventoRegistrado(
                new EventoRecibido(eventId, pacienteId, tipo, fechaHora, categoria, box), motivo, codigo);
    }
}
