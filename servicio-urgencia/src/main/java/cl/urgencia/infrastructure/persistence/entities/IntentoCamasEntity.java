package cl.urgencia.infrastructure.persistence.entities;

import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.OperacionCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "intento_camas")
public class IntentoCamasEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Instant hora;

    @Enumerated(EnumType.STRING)
    private OperacionCamas operacion;

    private String pacienteId;
    private String clave;
    private int numero;

    @Enumerated(EnumType.STRING)
    private ResultadoCamas resultado;

    private long ms;

    protected IntentoCamasEntity() {}

    public static IntentoCamasEntity from(IntentoCamas intento) {
        IntentoCamasEntity entity = new IntentoCamasEntity();
        entity.hora = intento.hora();
        entity.operacion = intento.operacion();
        entity.pacienteId = intento.pacienteId();
        entity.clave = intento.clave();
        entity.numero = intento.numero();
        entity.resultado = intento.resultado();
        entity.ms = intento.ms();
        return entity;
    }

    public IntentoCamas toDomain() {
        return new IntentoCamas(hora, operacion, pacienteId, clave, numero, resultado, ms);
    }
}
