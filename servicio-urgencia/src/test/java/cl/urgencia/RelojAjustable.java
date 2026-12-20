package cl.urgencia;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** La hora real, pero movida por la prueba: simula horas en milisegundos (plan.md, «Dos relojes»). */
public class RelojAjustable extends Clock {

    private volatile Instant ahora;

    public RelojAjustable(Instant ahora) {
        this.ahora = ahora;
    }

    public void avanzar(Duration duracion) {
        ahora = ahora.plus(duracion);
    }

    @Override
    public Instant instant() {
        return ahora;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
