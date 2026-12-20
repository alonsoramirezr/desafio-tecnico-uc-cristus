package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Alerta;
import java.util.List;

public interface RevisionUseCase {

    /** Detecta, sin esperar un evento nuevo, quién excedió su objetivo o escaló (D7). Devuelve las alertas nuevas. */
    List<Alerta> revisar();
}
