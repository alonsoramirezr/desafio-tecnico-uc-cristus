package cl.urgencia.domain.model;

import java.time.Instant;

/**
 * Una persona en la urgencia. No cambia: cada transición crea una nueva.
 *
 * <p>La categoría, la hora y el orden del triage son {@code null} hasta que lo recibe.
 */
public record Persona(
        String pacienteId,
        Estado estado,
        Instant horaLlegada,
        Categoria categoria,
        Instant horaTriage,
        Long ordenTriage) {

    public static Persona registrarLlegada(Evento.Llegada llegada) {
        return new Persona(llegada.pacienteId(), Estado.LLEGO, llegada.fechaHora(), null, null, null);
    }

    public Result<Persona> registrarTriage(Evento.Triage triage, long orden) {
        if (estado != Estado.LLEGO) {
            return Result.fail(pacienteId + " ya tiene un triage registrado", "TRIAGE_REPETIDO");
        }
        return Result.ok(
                new Persona(pacienteId, Estado.EN_ESPERA, horaLlegada, triage.categoria(), triage.fechaHora(), orden));
    }
}
