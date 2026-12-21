package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EventoServiceImpl implements EventoUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TiemposObjetivo tiemposObjetivo;
    private final ReglaSaturacion reglaSaturacion;
    private final RelojUrgenciaPort relojUrgenciaPort;
    private final RevisorDeAtrasos revisorDeAtrasos;
    private final ReaccionDeSolicitudes reaccionDeSolicitudes;

    public EventoServiceImpl(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            ReglaSaturacion reglaSaturacion,
            RelojUrgenciaPort relojUrgenciaPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.tiemposObjetivo = tiemposObjetivo;
        this.reglaSaturacion = reglaSaturacion;
        this.relojUrgenciaPort = relojUrgenciaPort;
        this.revisorDeAtrasos = new RevisorDeAtrasos(urgenciaRepositoryPort, tiemposObjetivo);
        this.reaccionDeSolicitudes = new ReaccionDeSolicitudes(urgenciaRepositoryPort);
    }

    /**
     * Aplica un evento a la vez (C4): dos copias simultáneas no se aplican dos veces. Entre varias copias del servicio
     * lo asegura el bloqueo de la base; {@code synchronized} lo asegura con los datos en memoria de las pruebas.
     */
    @Override
    public synchronized Registro registrar(EventoRecibido evento) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        return buscarAnterior(evento).orElseGet(() -> aplicar(evento));
    }

    @Override
    public synchronized Registro rechazar(EventoRecibido evento, String motivo, String codigo) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        return buscarAnterior(evento).orElseGet(() -> guardar(evento, Result.fail(motivo, codigo), List.of()));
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
                return Optional.of(new Registro(anterior, true, List.of(), List.of()));
            }
        }
        if (anteriores.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(guardar(
                evento,
                Result.fail(evento.eventId() + " ya se usó con otros datos", "EVENT_ID_REUTILIZADO"),
                List.of()));
    }

    private Registro aplicar(EventoRecibido recibido) {
        Result<Evento> evento = Evento.crear(
                recibido.eventId(),
                recibido.pacienteId(),
                recibido.tipo(),
                recibido.fechaHora(),
                recibido.categoria(),
                recibido.box());
        Result<Persona> result = switch (evento) {
            case Result.Success<Evento> s -> revisarHoraFutura(s.value());
            case Result.Failure<Evento> f -> Result.fail(f.errorMessage(), f.errorCode());
        };
        List<String> advertencias = new ArrayList<>();
        if (result instanceof Result.Success<Persona>(Persona value)) {
            advertencias.addAll(advertirBoxOcupado(value));
            // La hora va antes que la persona: ColaServiceImpl las lee al revés.
            avanzarUltimaHora(recibido.fechaHora());
            urgenciaRepositoryPort.save(value);
        }
        return guardar(recibido, result, advertencias);
    }

    private Registro guardar(EventoRecibido evento, Result<Persona> result, List<String> advertencias) {
        EventoRegistrado registrado = switch (result) {
            case Result.Success<Persona> s -> new EventoRegistrado(evento, null, null);
            case Result.Failure<Persona> f -> new EventoRegistrado(evento, f.errorMessage(), f.errorCode());
        };
        urgenciaRepositoryPort.saveEvento(registrado);
        registrarHistorial(registrado, result, advertencias);
        List<String> todas = new ArrayList<>(advertencias);
        if (result instanceof Result.Success<Persona>(Persona persona)) {
            List<String> deLaSolicitud = reaccionarEnSolicitud(persona, evento);
            deLaSolicitud.forEach(advertencia -> anotar(evento, TipoEntrada.ADVERTENCIA, advertencia));
            todas.addAll(deLaSolicitud);
        }
        List<Alerta> alertas = registrado.aceptado() ? revisarCola() : List.of();
        return new Registro(registrado, false, alertas, todas);
    }

    /** Lo que el evento cambió en la persona, o por qué se rechazó (FR26). Sin código de persona no hay a quién anotarlo. */
    private void registrarHistorial(EventoRegistrado registrado, Result<Persona> result, List<String> advertencias) {
        EventoRecibido evento = registrado.evento();
        if (evento.pacienteId() == null) {
            return;
        }
        String detalle = switch (result) {
            case Result.Success<Persona> s -> describirCambio(evento, s.value());
            case Result.Failure<Persona> f -> f.errorCode() + ": " + f.errorMessage();
        };
        TipoEntrada tipo = registrado.aceptado() ? TipoEntrada.CAMBIO_ESTADO : TipoEntrada.RECHAZO;
        anotar(evento, tipo, detalle);
        advertencias.forEach(advertencia -> anotar(evento, TipoEntrada.ADVERTENCIA, advertencia));
    }

    private void anotar(EventoRecibido evento, TipoEntrada tipo, String detalle) {
        urgenciaRepositoryPort.saveHistorial(
                new EntradaHistorial(evento.pacienteId(), evento.fechaHora(), tipo, detalle, evento.eventId()));
    }

    private static String describirCambio(EventoRecibido evento, Persona persona) {
        StringBuilder detalle = new StringBuilder(evento.tipo());
        if (evento.categoria() != null
                && persona.categoria() != null
                && evento.tipo().equals("triage")) {
            detalle.append(' ').append(persona.categoria());
        }
        if (evento.tipo().equals("inicio_atencion")) {
            detalle.append(" en ").append(persona.box());
        }
        return detalle.append(": ").append(persona.estado()).toString();
    }

    /**
     * Revisa atrasos, escalamientos y saturación con la hora del reloj, no la del evento: uno atrasado no hace
     * retroceder el reloj (FR21).
     */
    private List<Alerta> revisarCola() {
        Instant ahora = relojUrgenciaPort.ahora().orElseThrow(); // ya hay un evento aceptado
        Cola cola = Cola.en(ahora, urgenciaRepositoryPort.findEnEspera(), tiemposObjetivo);
        List<Alerta> alertas = new ArrayList<>(revisorDeAtrasos.revisar(cola));
        Optional<Alerta> ultimaAlerta = urgenciaRepositoryPort.findUltimaAlerta(TipoAlerta.SATURACION);
        Optional<Alerta> saturacion = reglaSaturacion.evaluar(cola, ultimaAlerta);
        saturacion.ifPresent(alerta -> {
            urgenciaRepositoryPort.saveAlerta(alerta);
            urgenciaRepositoryPort.saveAviso(Aviso.de(alerta));
            alertas.add(alerta);
        });
        return alertas;
    }

    /** Un evento muy en el futuro adelantaría la hora de la cola, y todos figurarían atrasados (D38). */
    private Result<Persona> revisarHoraFutura(Evento evento) {
        Optional<Instant> horaMaxima = relojUrgenciaPort.horaMaximaDeEvento();
        if (horaMaxima.isPresent() && evento.fechaHora().isAfter(horaMaxima.get())) {
            return Result.fail("la hora del evento está demasiado en el futuro", "FECHA_HORA_FUTURA");
        }
        return cambiarPersona(evento);
    }

    /** Un box ocupado se acepta con advertencia: el evento informa algo que ya ocurrió (FR6 y D4). */
    private List<String> advertirBoxOcupado(Persona persona) {
        if (persona.estado() != Estado.EN_ATENCION || persona.box() == null) {
            return List.of();
        }
        return urgenciaRepositoryPort
                .findEnAtencionConBox(persona.box())
                .filter(otra -> !otra.pacienteId().equals(persona.pacienteId()))
                .map(otra -> persona.box() + " está ocupado por " + otra.pacienteId())
                .stream()
                .toList();
    }

    /** Al iniciar la atención o egresar, la solicitud de box se cancela o su box queda por liberar (FR20 y FR30). */
    private List<String> reaccionarEnSolicitud(Persona persona, EventoRecibido evento) {
        return switch (persona.estado()) {
            case EN_ATENCION -> reaccionDeSolicitudes.alIniciarAtencion(persona, evento.fechaHora(), evento.eventId());
            case EGRESADA -> {
                reaccionDeSolicitudes.alEgresar(persona, evento.fechaHora(), evento.eventId());
                yield List.of();
            }
            case LLEGO, EN_ESPERA -> List.of();
        };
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
