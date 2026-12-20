package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.TipoAlerta;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "alerta")
public class AlertaEntity {

    private static final String SEPARADOR = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private TipoAlerta tipo;

    private Instant hora;
    private String detalle;
    private String pacienteIds;
    private String pacienteId;

    protected AlertaEntity() {}

    public static AlertaEntity from(Alerta alerta) {
        AlertaEntity entity = new AlertaEntity();
        entity.tipo = alerta.tipo();
        entity.hora = alerta.hora();
        entity.detalle = alerta.detalle();
        entity.pacienteIds = String.join(SEPARADOR, alerta.pacienteIds());
        entity.pacienteId = alerta.tipo() == TipoAlerta.TIEMPO_EXCEDIDO
                ? alerta.pacienteIds().getFirst()
                : null;
        return entity;
    }

    public Alerta toDomain() {
        List<String> ids = pacienteIds.isEmpty() ? List.of() : Arrays.asList(pacienteIds.split(SEPARADOR));
        return new Alerta(tipo, hora, detalle, ids);
    }
}
