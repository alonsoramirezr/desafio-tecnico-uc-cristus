package cl.urgencia.infrastructure.persistence;

import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Repository;

/** Los datos se pierden al reiniciar. El hito 2 lo reemplaza por PostgreSQL. */
@Repository
public class InMemoryUrgenciaRepository implements UrgenciaRepositoryPort {

    private final Map<String, Persona> personas = new ConcurrentHashMap<>();
    private final AtomicLong ultimoOrdenTriage = new AtomicLong();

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
    public long nextOrdenTriage() {
        return ultimoOrdenTriage.incrementAndGet();
    }
}
