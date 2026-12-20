package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Result;
import java.util.List;

public interface AlertaUseCase {

    /** Las alertas emitidas, de la más antigua a la más reciente. Con tipo, solo las de ese tipo (FR32). */
    Result<List<Alerta>> listar(String tipo);
}
