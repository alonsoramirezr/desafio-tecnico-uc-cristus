package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Result;
import java.util.List;

public interface PersonaUseCase {

    /** El historial de la persona, en el orden en que se registró (FR26). Sin entradas, no existe (D43). */
    Result<List<EntradaHistorial>> registro(String pacienteId);
}
