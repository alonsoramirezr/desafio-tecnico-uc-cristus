package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.Result;
import java.time.Instant;

public interface ColaUseCase {

    /** Muestra la cola en el instante indicado o, si es {@code null}, en la hora del reloj de la urgencia (D39). */
    Result<Cola> consultar(Instant instante);
}
