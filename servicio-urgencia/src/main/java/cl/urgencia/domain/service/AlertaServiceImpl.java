package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.ports.in.AlertaUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.List;

public class AlertaServiceImpl implements AlertaUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public AlertaServiceImpl(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    @Override
    public Result<List<Alerta>> listar(String tipo) {
        if (tipo == null) {
            return Result.ok(urgenciaRepositoryPort.findAlertas());
        }
        return switch (TipoAlerta.desde(tipo)) {
            case Result.Success<TipoAlerta> s ->
                Result.ok(urgenciaRepositoryPort.findAlertas().stream()
                        .filter(alerta -> alerta.tipo() == s.value())
                        .toList());
            case Result.Failure<TipoAlerta> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
    }
}
