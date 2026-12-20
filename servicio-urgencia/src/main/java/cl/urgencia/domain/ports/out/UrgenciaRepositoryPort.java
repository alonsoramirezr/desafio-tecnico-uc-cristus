package cl.urgencia.domain.ports.out;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.TipoAlerta;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface UrgenciaRepositoryPort {

    Optional<Persona> findPersona(String pacienteId);

    List<Persona> findEnEspera();

    void save(Persona persona);

    /** Los eventos recibidos con ese {@code event_id}. Hay más de uno si se reutilizó con otros datos (D33). */
    List<EventoRegistrado> findEventos(String eventId);

    /** En el orden en que llegaron. */
    List<EventoRegistrado> findRechazados();

    void saveEvento(EventoRegistrado evento);

    /** La hora más reciente entre los eventos aceptados, o vacío si todavía no hay (D28). */
    Optional<Instant> findUltimaHora();

    void saveUltimaHora(Instant ultimaHora);

    void saveAlerta(Alerta alerta);

    /** En el orden en que se emitieron. */
    List<Alerta> findAlertas();

    Optional<Alerta> findUltimaAlerta(TipoAlerta tipo);

    /** Entrega un número mayor en cada llamada. Es el último desempate de la cola (D16). */
    long nextOrdenTriage();
}
