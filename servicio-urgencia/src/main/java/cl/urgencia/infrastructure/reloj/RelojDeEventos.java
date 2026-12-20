package cl.urgencia.infrastructure.reloj;

import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Avanza con los eventos: marca la hora más reciente ya procesada. Es el de la demo, porque los datos son del 16-12-2026
 * (E1 y D39).
 */
public class RelojDeEventos implements RelojUrgenciaPort {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final Duration margenFuturo;

    public RelojDeEventos(UrgenciaRepositoryPort urgenciaRepositoryPort, Duration margenFuturo) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.margenFuturo = margenFuturo;
    }

    @Override
    public Optional<Instant> ahora() {
        return urgenciaRepositoryPort.findUltimaHora();
    }

    /** El primer evento no tiene con qué compararse. */
    @Override
    public Optional<Instant> horaMaximaDeEvento() {
        return urgenciaRepositoryPort.findUltimaHora().map(ultimaHora -> ultimaHora.plus(margenFuturo));
    }
}
