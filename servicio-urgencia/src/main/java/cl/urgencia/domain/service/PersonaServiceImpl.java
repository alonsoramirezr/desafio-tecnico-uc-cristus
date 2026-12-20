package cl.urgencia.domain.service;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.PersonaUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.List;

public class PersonaServiceImpl implements PersonaUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public PersonaServiceImpl(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    @Override
    public Result<List<EntradaHistorial>> registro(String pacienteId) {
        if (pacienteId == null || !pacienteId.matches(Evento.FORMATO_CODIGO)) {
            return Result.fail("paciente_id debe tener de 1 a 50 letras, números o guiones", "PACIENTE_ID_INVALIDO");
        }
        List<EntradaHistorial> historial = urgenciaRepositoryPort.findHistorial(pacienteId);
        if (historial.isEmpty()) {
            return Result.fail("la persona no tiene registro", "PERSONA_NO_ENCONTRADA");
        }
        return Result.ok(historial);
    }
}
