package cl.urgencia.infrastructure.persistence;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Repository;

/** Los datos se pierden al reiniciar. El hito 2 lo reemplaza por PostgreSQL. */
@Repository
public class InMemoryUrgenciaRepository implements UrgenciaRepositoryPort {

    private final Map<String, Persona> personas = new ConcurrentHashMap<>();
    private final Queue<EventoRegistrado> eventos = new ConcurrentLinkedQueue<>();
    private final Queue<Alerta> alertas = new ConcurrentLinkedQueue<>();
    private final AtomicLong ultimoOrdenTriage = new AtomicLong();
    private volatile Instant ultimaHora;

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
}
