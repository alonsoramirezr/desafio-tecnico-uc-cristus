package cl.urgencia.infrastructure.reloj;

import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** La hora real, para la operación normal (E1). Las pruebas le pasan un reloj que controlan. */
public class RelojReal implements RelojUrgenciaPort {

    private final Clock clock;
    private final Duration margenFuturo;

    public RelojReal(Clock clock, Duration margenFuturo) {
        this.clock = clock;
        this.margenFuturo = margenFuturo;
    }

    @Override
    public Optional<Instant> ahora() {
        return Optional.of(clock.instant());
    }

    @Override
    public Optional<Instant> horaMaximaDeEvento() {
        return Optional.of(clock.instant().plus(margenFuturo));
    }
}
