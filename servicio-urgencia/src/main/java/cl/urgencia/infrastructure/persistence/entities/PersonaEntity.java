package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.Persona;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "persona")
public class PersonaEntity {

    @Id
    private String pacienteId;

    @Enumerated(EnumType.STRING)
    private Estado estado;

    private Instant horaLlegada;

    @Enumerated(EnumType.STRING)
    private Categoria categoria;

    private Instant horaTriage;
    private Long ordenTriage;
    private Instant ultimaHora;
    private String box;

    protected PersonaEntity() {}

    public static PersonaEntity from(Persona persona) {
        PersonaEntity entity = new PersonaEntity();
        entity.pacienteId = persona.pacienteId();
        entity.estado = persona.estado();
        entity.horaLlegada = persona.horaLlegada();
        entity.categoria = persona.categoria();
        entity.horaTriage = persona.horaTriage();
        entity.ordenTriage = persona.ordenTriage();
        entity.ultimaHora = persona.ultimaHora();
        entity.box = persona.box();
        return entity;
    }

    public Persona toDomain() {
        return new Persona(pacienteId, estado, horaLlegada, categoria, horaTriage, ordenTriage, ultimaHora, box);
    }
}
