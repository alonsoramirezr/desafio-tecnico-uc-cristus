package cl.urgencia.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * La pausa compartida de las personas pendientes (D-4). {@code proximoIntento} es {@code null} si no hay pausa: se
 * puede llamar de inmediato. {@code sinRespuesta} distingue una caída de camas de la falta de boxes: solo en una caída
 * las liberaciones también esperan la pausa (D57).
 */
public record EstadoCamas(Duration pausa, Instant proximoIntento, boolean sinRespuesta) {

    public boolean pausaVencida(Instant instante) {
        return proximoIntento == null || !instante.isBefore(proximoIntento);
    }

    public boolean permiteLiberar(Instant instante) {
        return !sinRespuesta || pausaVencida(instante);
    }
}
