package cl.urgencia.domain.model;

import java.time.Duration;
import java.util.List;

/**
 * Cómo se llama a camas (T24, FR14, D-4 y D54 a D57): 3 intentos con pausas entre ellos, y una pausa compartida para
 * las personas pendientes que se duplica desde la inicial hasta la máxima. {@code reserva} es cuánto se reserva una
 * solicitud mientras se llama: más que el peor caso de los 3 intentos.
 */
public record PoliticaCamas(
        int intentos,
        List<Duration> pausasEntreIntentos,
        Duration pausaInicial,
        Duration pausaMaxima,
        Duration reserva) {

    public PoliticaCamas {
        pausasEntreIntentos = List.copyOf(pausasEntreIntentos);
    }

    /** La pausa antes del intento indicado, contando desde 1. */
    public Duration pausaAntesDe(int intento) {
        return pausasEntreIntentos.get(Math.min(intento - 2, pausasEntreIntentos.size() - 1));
    }

    public Duration siguientePausa(Duration pausa) {
        Duration doble = pausa.multipliedBy(2);
        return doble.compareTo(pausaMaxima) > 0 ? pausaMaxima : doble;
    }
}
