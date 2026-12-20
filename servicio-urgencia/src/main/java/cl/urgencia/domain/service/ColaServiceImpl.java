package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.ColaUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class ColaServiceImpl implements ColaUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TiemposObjetivo tiemposObjetivo;
    private final RelojUrgenciaPort relojUrgenciaPort;

    public ColaServiceImpl(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            RelojUrgenciaPort relojUrgenciaPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.tiemposObjetivo = tiemposObjetivo;
        this.relojUrgenciaPort = relojUrgenciaPort;
    }

    @Override
    public Result<Cola> consultar(Instant instante) {
        // Primero las personas y después la hora: si entra un evento entre medio, ninguna espera es negativa.
        List<Persona> enEspera = urgenciaRepositoryPort.findEnEspera();
        Optional<Instant> ultimaHora = urgenciaRepositoryPort.findUltimaHora();

        if (instante == null) {
            return Result.ok(Cola.en(relojUrgenciaPort.ahora().orElse(null), enEspera, tiemposObjetivo));
        }
        if (ultimaHora.isPresent() && instante.isBefore(ultimaHora.get())) {
            return Result.fail(
                    "el instante es anterior al último evento aceptado", "INSTANTE_ANTERIOR_AL_ULTIMO_EVENTO");
        }
        return Result.ok(Cola.en(instante, enEspera, tiemposObjetivo));
    }
}
