package cl.urgencia.domain.ports.out;

import cl.urgencia.domain.model.ResultadoCamas;
import java.util.Map;

/** La respuesta a la consulta de estado: el box de cada clave vigente, si camas respondió ({@code CONSULTADO}). */
public record EstadoDeCamas(ResultadoCamas resultado, Map<String, String> boxesPorClave) {

    public EstadoDeCamas {
        boxesPorClave = Map.copyOf(boxesPorClave);
    }
}
