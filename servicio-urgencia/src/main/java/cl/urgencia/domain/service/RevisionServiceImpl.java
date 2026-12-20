package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class RevisionServiceImpl implements RevisionUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TiemposObjetivo tiemposObjetivo;
    private final RelojUrgenciaPort relojUrgenciaPort;
    private final RevisorDeAtrasos revisorDeAtrasos;

    public RevisionServiceImpl(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            RelojUrgenciaPort relojUrgenciaPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.tiemposObjetivo = tiemposObjetivo;
        this.relojUrgenciaPort = relojUrgenciaPort;
        this.revisorDeAtrasos = new RevisorDeAtrasos(urgenciaRepositoryPort, tiemposObjetivo);
    }

    @Override
    public List<Alerta> revisar() {
        urgenciaRepositoryPort.bloquearProcesamiento();
        Optional<Instant> ahora = relojUrgenciaPort.ahora();
        if (ahora.isEmpty()) {
            return List.of();
        }
        return revisorDeAtrasos.revisar(Cola.en(ahora.get(), urgenciaRepositoryPort.findEnEspera(), tiemposObjetivo));
    }
}
