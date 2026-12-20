package cl.urgencia.domain;

import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Un reloj que la prueba mueve a mano, como la hora real en operación. */
public class RelojFijo implements RelojUrgenciaPort {

    private static final Duration MARGEN_FUTURO = Duration.ofMinutes(5);

    private Instant ahora;

    public RelojFijo(Instant ahora) {
        this.ahora = ahora;
    }

    public void poner(Instant nuevaHora) {
        this.ahora = nuevaHora;
    }

    @Override
    public Optional<Instant> ahora() {
        return Optional.of(ahora);
    }

    @Override
    public Optional<Instant> horaMaximaDeEvento() {
        return Optional.of(ahora.plus(MARGEN_FUTURO));
    }
}
