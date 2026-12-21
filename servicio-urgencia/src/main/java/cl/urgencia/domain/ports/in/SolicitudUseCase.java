package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.PedidoBox;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.SolicitudBox;
import java.util.List;

public interface SolicitudUseCase {

    /** Pide box para la persona, que debe ser la siguiente de la cola sin solicitud (FR13, FR35 y D21). */
    PedidoBox pedir(String pacienteId);

    /** Todas las solicitudes en el orden en que se pidieron; con situación, solo las de esa situación (D63). */
    Result<List<SolicitudBox>> listar(String situacion);
}
