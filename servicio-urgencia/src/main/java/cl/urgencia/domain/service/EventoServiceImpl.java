package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.Optional;

public class EventoServiceImpl implements EventoUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public EventoServiceImpl(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    /** Es {@code synchronized} para aplicar un evento a la vez (C4). En el hito 2 lo asegura la base de datos. */
    @Override
    public synchronized Result<Persona> registrar(
            String eventId, String pacienteId, String tipo, Instant fechaHora, Integer categoria, String box) {
        Result<Evento> evento = Evento.crear(eventId, pacienteId, tipo, fechaHora, categoria, box);
        Result<Persona> result = switch (evento) {
            case Result.Success<Evento> s -> aplicar(s.value());
            case Result.Failure<Evento> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
        if (result instanceof Result.Success<Persona>(Persona value)) {
            // La hora va antes que la persona: ColaServiceImpl las lee al revés.
            avanzarUltimaHora(fechaHora);
            urgenciaRepositoryPort.save(value);
        }
        return result;
    }

    /** Un evento atrasado no la hace retroceder. */
    private void avanzarUltimaHora(Instant fechaHora) {
        Optional<Instant> ultimaHora = urgenciaRepositoryPort.findUltimaHora();
        if (ultimaHora.isEmpty() || fechaHora.isAfter(ultimaHora.get())) {
            urgenciaRepositoryPort.saveUltimaHora(fechaHora);
        }
    }

    private Result<Persona> aplicar(Evento evento) {
        return switch (evento) {
            case Evento.Llegada llegada -> aplicarLlegada(llegada);
            case Evento.Triage triage -> aplicarTriage(triage);
            case Evento.InicioAtencion inicio -> aplicarInicioAtencion(inicio);
            case Evento.Alta alta -> aplicarEgreso(alta);
            case Evento.Hospitalizacion hospitalizacion -> aplicarEgreso(hospitalizacion);
        };
    }

    private Result<Persona> aplicarLlegada(Evento.Llegada llegada) {
        if (urgenciaRepositoryPort.findPersona(llegada.pacienteId()).isPresent()) {
            return Result.fail(llegada.pacienteId() + " ya tiene una llegada registrada", "LLEGADA_REPETIDA");
        }
        return Result.ok(Persona.registrarLlegada(llegada));
    }

    private Result<Persona> aplicarTriage(Evento.Triage triage) {
        Optional<Persona> persona = urgenciaRepositoryPort.findPersona(triage.pacienteId());
        if (persona.isEmpty()) {
            return Result.fail(triage.pacienteId() + " no tiene una llegada registrada", "TRIAGE_SIN_LLEGADA");
        }
        return persona.get().registrarTriage(triage, urgenciaRepositoryPort.nextOrdenTriage());
    }

    private Result<Persona> aplicarInicioAtencion(Evento.InicioAtencion inicio) {
        Optional<Persona> persona = urgenciaRepositoryPort.findPersona(inicio.pacienteId());
        if (persona.isEmpty()) {
            return Persona.inicioSinTriage(inicio.pacienteId());
        }
        return persona.get().iniciarAtencion(inicio);
    }

    private Result<Persona> aplicarEgreso(Evento egreso) {
        Optional<Persona> persona = urgenciaRepositoryPort.findPersona(egreso.pacienteId());
        if (persona.isEmpty()) {
            return Persona.egresoSinAtencion(egreso.pacienteId());
        }
        return persona.get().egresar(egreso.fechaHora());
    }
}
