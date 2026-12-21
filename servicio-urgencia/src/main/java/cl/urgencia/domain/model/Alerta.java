package cl.urgencia.domain.model;

import java.time.Instant;
import java.util.List;

/** Un aviso para el jefe de turno, con las personas a las que se refiere (FR32 y D35). */
public record Alerta(TipoAlerta tipo, Instant hora, String detalle, List<String> pacienteIds) {

    public Alerta {
        pacienteIds = List.copyOf(pacienteIds);
    }

    public static Alerta saturacion(Instant hora, List<String> pacienteIds) {
        return new Alerta(TipoAlerta.SATURACION, hora, pacienteIds.size() + " personas en espera en C3", pacienteIds);
    }

    /** Se compara con la categoría original (D8). La hora es la de la revisión que lo detectó (D40). */
    public static Alerta tiempoExcedido(Instant hora, PersonaEnCola enCola, long objetivoMin) {
        Persona persona = enCola.persona();
        String detalle = "%s espera %d min > objetivo %d min de %s"
                .formatted(persona.pacienteId(), enCola.esperaMin(), objetivoMin, persona.categoria());
        return new Alerta(TipoAlerta.TIEMPO_EXCEDIDO, hora, detalle, List.of(persona.pacienteId()));
    }

    /** Una sola por persona (D25). */
    public static Alerta pendienteBox(Instant hora, String pacienteId, MotivoPendiente motivo) {
        return new Alerta(
                TipoAlerta.PENDIENTE_BOX,
                hora,
                pacienteId + " pendiente de box: " + motivo.descripcion(),
                List.of(pacienteId));
    }
}
