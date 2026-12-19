package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Registro;
import java.util.List;

public interface EventoUseCase {

    /** Aplica el evento, o indica por qué se rechazó. Un repetido no cambia nada y devuelve el resultado original. */
    Registro registrar(EventoRecibido evento);

    /** Registra como rechazado un evento cuyos datos no se pudieron interpretar. También reconoce repetidos. */
    Registro rechazar(EventoRecibido evento, String motivo, String codigo);

    /** Los eventos rechazados, en el orden en que llegaron (FR4). */
    List<EventoRegistrado> listarRechazos();
}
