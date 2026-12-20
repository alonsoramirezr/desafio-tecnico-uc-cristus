package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "aviso")
public class AvisoEntity {

    private static final String SEPARADOR = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String tipo;
    private Instant hora;
    private String detalle;
    private String pacienteIds;

    protected AvisoEntity() {}

    public static AvisoEntity from(Aviso aviso) {
        AvisoEntity entity = new AvisoEntity();
        entity.tipo = aviso.tipo();
        entity.hora = aviso.hora();
        entity.detalle = aviso.detalle();
        entity.pacienteIds = String.join(SEPARADOR, aviso.pacienteIds());
        return entity;
    }

    public AvisoEmitido toDomain() {
        List<String> ids = pacienteIds.isEmpty() ? List.of() : Arrays.asList(pacienteIds.split(SEPARADOR));
        return new AvisoEmitido(id, new Aviso(tipo, hora, detalle, ids));
    }
}
