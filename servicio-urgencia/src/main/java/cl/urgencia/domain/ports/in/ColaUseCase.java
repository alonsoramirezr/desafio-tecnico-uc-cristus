package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.Result;
import java.time.Instant;

public interface ColaUseCase {

    /** Muestra la cola en el instante indicado, o en la hora del último evento aceptado si es {@code null}. */
    Result<Cola> consultar(Instant instante);
}
