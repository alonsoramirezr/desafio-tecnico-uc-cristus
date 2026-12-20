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
}
