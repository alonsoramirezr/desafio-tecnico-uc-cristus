package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EstadoCamas;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/** Datos en memoria, para probar las reglas sin base de datos (plan.md, F1). */
public class InMemoryUrgenciaRepository implements UrgenciaRepositoryPort {

    private final Map<String, Persona> personas = new ConcurrentHashMap<>();
    private final Queue<EventoRegistrado> eventos = new ConcurrentLinkedQueue<>();
    private final Queue<Alerta> alertas = new ConcurrentLinkedQueue<>();
    private final Queue<EntradaHistorial> historial = new ConcurrentLinkedQueue<>();
    private final Queue<AvisoEmitido> avisos = new ConcurrentLinkedQueue<>();
    private final AtomicLong ultimoAviso = new AtomicLong();
    private final AtomicLong ultimoOrdenTriage = new AtomicLong();
    private volatile Instant ultimaHora;
    private final Map<String, SolicitudBox> solicitudes = new ConcurrentHashMap<>();
    private final List<String> ordenSolicitudes = new CopyOnWriteArrayList<>();
    private final Queue<IntentoCamas> intentos = new ConcurrentLinkedQueue<>();
    private volatile EstadoCamas estadoCamas;

    @Override
    public void bloquearProcesamiento() {
        // EventoServiceImpl ya es synchronized.
    }

    @Override
    public Optional<Persona> findEnAtencionConBox(String box) {
        return personas.values().stream()
                .filter(persona -> persona.estado() == Estado.EN_ATENCION && box.equals(persona.box()))
                .findFirst();
    }

    @Override
    public Set<String> findPacientesConAlerta(TipoAlerta tipo) {
        return alertas.stream()
                .filter(alerta -> alerta.tipo() == tipo && tipo == TipoAlerta.TIEMPO_EXCEDIDO)
                .map(alerta -> alerta.pacienteIds().getFirst())
                .collect(Collectors.toSet());
    }

    @Override
    public void saveAviso(Aviso aviso) {
        avisos.add(new AvisoEmitido(ultimoAviso.incrementAndGet(), aviso));
    }

    @Override
    public List<AvisoEmitido> findAvisosDespuesDe(long id) {
        return avisos.stream().filter(emitido -> emitido.id() > id).toList();
    }

    @Override
    public long findUltimoAvisoId() {
        return ultimoAviso.get();
    }

    @Override
    public void saveHistorial(EntradaHistorial entrada) {
        historial.add(entrada);
    }

    @Override
    public List<EntradaHistorial> findHistorial(String pacienteId) {
        return historial.stream()
                .filter(entrada -> entrada.pacienteId().equals(pacienteId))
                .toList();
    }

    @Override
    public Set<String> findPacientesEscalados() {
        return historial.stream()
                .filter(entrada -> entrada.tipo() == TipoEntrada.ESCALAMIENTO)
                .map(EntradaHistorial::pacienteId)
                .collect(Collectors.toSet());
    }

    @Override
    public Optional<Persona> findPersona(String pacienteId) {
        return Optional.ofNullable(personas.get(pacienteId));
    }

    @Override
    public List<Persona> findEnEspera() {
        return personas.values().stream()
                .filter(persona -> persona.estado() == Estado.EN_ESPERA)
                .toList();
    }

    @Override
    public void save(Persona persona) {
        personas.put(persona.pacienteId(), persona);
    }

    @Override
    public List<EventoRegistrado> findEventos(String eventId) {
        return eventos.stream()
                .filter(registrado -> eventId.equals(registrado.evento().eventId()))
                .toList();
    }

    @Override
    public List<EventoRegistrado> findRechazados() {
        return eventos.stream().filter(registrado -> !registrado.aceptado()).toList();
    }

    @Override
    public void saveEvento(EventoRegistrado evento) {
        eventos.add(evento);
    }

    @Override
    public Optional<Instant> findUltimaHora() {
        return Optional.ofNullable(ultimaHora);
    }

    @Override
    public void saveUltimaHora(Instant ultimaHora) {
        this.ultimaHora = ultimaHora;
    }

    @Override
    public void saveAlerta(Alerta alerta) {
        alertas.add(alerta);
    }

    @Override
    public List<Alerta> findAlertas() {
        return List.copyOf(alertas);
    }

    @Override
    public Optional<Alerta> findUltimaAlerta(TipoAlerta tipo) {
        return alertas.stream().filter(alerta -> alerta.tipo() == tipo).reduce((anterior, ultima) -> ultima);
    }

    @Override
    public long nextOrdenTriage() {
        return ultimoOrdenTriage.incrementAndGet();
    }

    @Override
    public Optional<SolicitudBox> findSolicitud(String pacienteId) {
        return Optional.ofNullable(solicitudes.get(pacienteId));
    }

    @Override
    public List<SolicitudBox> findSolicitudes() {
        return ordenSolicitudes.stream().map(solicitudes::get).toList();
    }

    @Override
    public void saveSolicitud(SolicitudBox solicitud) {
        if (solicitudes.put(solicitud.pacienteId(), solicitud) == null) {
            ordenSolicitudes.add(solicitud.pacienteId());
        }
    }

    @Override
    public EstadoCamas findEstadoCamas(Duration pausaInicial) {
        return estadoCamas == null ? new EstadoCamas(pausaInicial, null, false) : estadoCamas;
    }

    @Override
    public void saveEstadoCamas(EstadoCamas estado) {
        this.estadoCamas = estado;
    }

    @Override
    public void saveIntento(IntentoCamas intento) {
        intentos.add(intento);
    }

    @Override
    public List<IntentoCamas> findIntentos() {
        return List.copyOf(intentos);
    }
}
