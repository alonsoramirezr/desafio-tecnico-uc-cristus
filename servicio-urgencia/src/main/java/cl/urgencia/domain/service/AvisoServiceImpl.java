package cl.urgencia.domain.service;

import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.ports.in.AvisoUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.List;

public class AvisoServiceImpl implements AvisoUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public AvisoServiceImpl(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    @Override
    public long ultimoId() {
        return urgenciaRepositoryPort.findUltimoAvisoId();
    }

    @Override
    public List<AvisoEmitido> despuesDe(long id) {
        return urgenciaRepositoryPort.findAvisosDespuesDe(id);
    }
}
