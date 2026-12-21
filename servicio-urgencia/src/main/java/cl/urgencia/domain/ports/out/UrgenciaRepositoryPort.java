package cl.urgencia.domain.ports.out;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.EstadoCamas;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoAlerta;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface UrgenciaRepositoryPort {

    /** Espera a que termine cualquier otro procesamiento: los eventos se aplican de a uno (C4). */
    void bloquearProcesamiento();

    Optional<Persona> findPersona(String pacienteId);

    List<Persona> findEnEspera();

    /** Quien está en atención en ese box, si hay alguien (FR6). */
    Optional<Persona> findEnAtencionConBox(String box);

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

    /** Las personas que ya tienen una alerta de ese tipo. */
    Set<String> findPacientesConAlerta(TipoAlerta tipo);

    /**
     * Se guarda con el procesamiento bloqueado, así los números se confirman en orden y quien lee los avisos nuevos no se
     * salta ninguno (G3).
     */
    void saveAviso(Aviso aviso);

    /** Los avisos con número mayor, en orden. */
    List<AvisoEmitido> findAvisosDespuesDe(long id);

    /** El número del último aviso, o 0 si no hay. */
    long findUltimoAvisoId();

    void saveHistorial(EntradaHistorial entrada);

    /** En el orden en que se registró (FR26). */
    List<EntradaHistorial> findHistorial(String pacienteId);

    /** Las personas cuyo escalamiento ya quedó en el historial. */
    Set<String> findPacientesEscalados();

    /** Entrega un número mayor en cada llamada. Es el último desempate de la cola (D16). */
    long nextOrdenTriage();

    Optional<SolicitudBox> findSolicitud(String pacienteId);

    /** En el orden en que se pidieron. */
    List<SolicitudBox> findSolicitudes();

    void saveSolicitud(SolicitudBox solicitud);

    /** La pausa compartida; sin datos, la inicial y sin próximo intento. */
    EstadoCamas findEstadoCamas(Duration pausaInicial);

    void saveEstadoCamas(EstadoCamas estado);

    void saveIntento(IntentoCamas intento);

    List<IntentoCamas> findIntentos();
}
