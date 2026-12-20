package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.AvisoEmitido;
import java.util.List;

public interface AvisoUseCase {

    /** El número del último aviso emitido, o 0 si todavía no hay. Una conexión nueva parte desde aquí (D44). */
    long ultimoId();

    /** Los avisos posteriores a ese número, en el orden en que se emitieron. */
    List<AvisoEmitido> despuesDe(long id);
}
