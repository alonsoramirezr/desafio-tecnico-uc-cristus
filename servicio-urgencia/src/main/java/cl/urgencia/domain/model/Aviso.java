package cl.urgencia.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Lo que se avisa en vivo a quien esté conectado (FR32 y D42). Hoy son las alertas; en el hito 5 también los resultados
 * de las solicitudes de box, por eso el tipo es un texto y no un {@link TipoAlerta}.
 */
public record Aviso(String tipo, Instant hora, String detalle, List<String> pacienteIds) {

    public Aviso {
        pacienteIds = List.copyOf(pacienteIds);
    }

    public static Aviso de(Alerta alerta) {
        return new Aviso(alerta.tipo().name(), alerta.hora(), alerta.detalle(), alerta.pacienteIds());
    }

    /** El box llegó: se avisa en vivo, pero no es una alerta (D58). */
    public static Aviso boxAsignado(Instant hora, String pacienteId, String box) {
        return new Aviso("BOX_ASIGNADO", hora, box + " asignado a " + pacienteId, List.of(pacienteId));
    }
}
