package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Result;
import java.time.Instant;

public interface EventoUseCase {

    /** Aplica el evento y devuelve cómo quedó la persona, o el motivo del rechazo. */
    Result<Persona> registrar(
            String eventId, String pacienteId, String tipo, Instant fechaHora, Integer categoria, String box);
}
