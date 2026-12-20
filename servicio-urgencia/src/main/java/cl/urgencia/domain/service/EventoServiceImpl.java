package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public class EventoServiceImpl implements EventoUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TiemposObjetivo tiemposObjetivo;
    private final ReglaSaturacion reglaSaturacion;

    public EventoServiceImpl(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            ReglaSaturacion reglaSaturacion) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.tiemposObjetivo = tiemposObjetivo;
        this.reglaSaturacion = reglaSaturacion;
    }

    /**
     * Es {@code synchronized} para aplicar un evento a la vez (C4): dos copias simultáneas no se aplican dos veces. En el
     * hito 2 lo asegura la base de datos.
     */
    @Override
    public synchronized Registro registrar(EventoRecibido evento) {
        return buscarAnterior(evento).orElseGet(() -> guardar(evento, aplicar(evento)));
    }

    @Override
    public synchronized Registro rechazar(EventoRecibido evento, String motivo, String codigo) {
        return buscarAnterior(evento).orElseGet(() -> guardar(evento, Result.fail(motivo, codigo)));
    }

    @Override
    public List<EventoRegistrado> listarRechazos() {
        return urgenciaRepositoryPort.findRechazados();
    }

    /** Responde por un {@code event_id} que ya llegó (FR3 y D33), o vacío si es nuevo. */
    private Optional<Registro> buscarAnterior(EventoRecibido evento) {
        if (evento.eventId() == null) {
            return Optional.empty();
        }
        List<EventoRegistrado> anteriores = urgenciaRepositoryPort.findEventos(evento.eventId());
        for (EventoRegistrado anterior : anteriores) {
            if (anterior.evento().equals(evento)) {
                return Optional.of(new Registro(anterior, true, List.of()));
            }
        }
        if (anteriores.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(
                guardar(evento, Result.fail(evento.eventId() + " ya se usó con otros datos", "EVENT_ID_REUTILIZADO")));
    }

    private Registro guardar(EventoRecibido evento, Result<Persona> result) {
        EventoRegistrado registrado = switch (result) {
            case Result.Success<Persona> s -> new EventoRegistrado(evento, null, null);
            case Result.Failure<Persona> f -> new EventoRegistrado(evento, f.errorMessage(), f.errorCode());
        };
        urgenciaRepositoryPort.saveEvento(registrado);
        return new Registro(registrado, false, registrado.aceptado() ? evaluarSaturacion() : List.of());
    }

    /** Usa la hora más reciente, no la del evento: uno atrasado no hace retroceder el reloj (FR21). */
    private List<Alerta> evaluarSaturacion() {
        Instant ahora = urgenciaRepositoryPort.findUltimaHora().orElseThrow(); // ya hay un evento aceptado
        Cola cola = Cola.en(ahora, urgenciaRepositoryPort.findEnEspera(), tiemposObjetivo);
        Optional<Alerta> ultimaAlerta = urgenciaRepositoryPort.findUltimaAlerta(TipoAlerta.SATURACION);
        Optional<Alerta> alerta = reglaSaturacion.evaluar(cola, ultimaAlerta);
        alerta.ifPresent(urgenciaRepositoryPort::saveAlerta);
        return alerta.stream().toList();
    }

    private Result<Persona> aplicar(EventoRecibido recibido) {
        Result<Evento> evento = Evento.crear(
                recibido.eventId(),
                recibido.pacienteId(),
                recibido.tipo(),
                recibido.fechaHora(),
                recibido.categoria(),
                recibido.box());
        Result<Persona> result = switch (evento) {
            case Result.Success<Evento> s -> cambiarPersona(s.value());
            case Result.Failure<Evento> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
        if (result instanceof Result.Success<Persona>(Persona value)) {
            // La hora va antes que la persona: ColaServiceImpl las lee al revés.
            avanzarUltimaHora(recibido.fechaHora());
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

    private Result<Persona> cambiarPersona(Evento evento) {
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
