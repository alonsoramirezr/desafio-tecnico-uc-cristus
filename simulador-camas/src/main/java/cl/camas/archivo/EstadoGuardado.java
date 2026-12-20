package cl.camas.archivo;

import cl.camas.servicio.Asignacion;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** Lo que el simulador guarda en su archivo (D18 y D53). */
public record EstadoGuardado(
        @JsonProperty("asignaciones") List<Asignacion> asignaciones,
        @JsonProperty("claves_liberadas") List<String> clavesLiberadas) {

    public static EstadoGuardado vacio() {
        return new EstadoGuardado(List.of(), List.of());
    }
}
