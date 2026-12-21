package cl.urgencia.domain;

import static cl.urgencia.domain.ReglasDePrueba.SATURACION;
import static cl.urgencia.domain.ReglasDePrueba.TIEMPOS;
import static cl.urgencia.domain.ReglasDePrueba.relojDeEventos;

import cl.urgencia.RelojAjustable;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.PedidoBox;
import cl.urgencia.domain.model.PoliticaCamas;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.service.EventoServiceImpl;
import cl.urgencia.domain.service.ProcesadorSolicitudes;
import cl.urgencia.domain.service.SolicitudServiceImpl;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * La urgencia completa en memoria, con camas falso y la hora técnica simulada: las pausas avanzan el reloj en vez de
 * esperar, así dos horas de caída toman milisegundos (plan.md, «Dos relojes»).
 */
public class UrgenciaConCamas {

    public static final PoliticaCamas POLITICA = new PoliticaCamas(
            3,
            List.of(Duration.ofMillis(500), Duration.ofSeconds(1)),
            Duration.ofSeconds(5),
            Duration.ofSeconds(60),
            Duration.ofSeconds(15));

    public final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    public final RelojAjustable reloj = new RelojAjustable(Instant.parse("2026-12-16T15:00:00Z"));
    public final CamasFalso camas;
    private final RelojUrgenciaPort relojUrgencia = relojDeEventos(repository);
    private final EventoServiceImpl eventos = new EventoServiceImpl(repository, TIEMPOS, SATURACION, relojUrgencia);
    private final SolicitudServiceImpl solicitudes =
            new SolicitudServiceImpl(repository, new TransaccionDirecta(), reloj, relojUrgencia, TIEMPOS);
    private int numeroEvento;

    public UrgenciaConCamas(int boxes) {
        this.camas = new CamasFalso(boxes, reloj);
    }

    /** Un procesador nuevo sobre los mismos datos, como otra instancia o el servicio reiniciado. */
    public ProcesadorSolicitudes procesador() {
        return new ProcesadorSolicitudes(
                repository, camas, new TransaccionDirecta(), reloj::avanzar, reloj, relojUrgencia, TIEMPOS, POLITICA);
    }

    public Registro evento(String pacienteId, String tipo, String hora, Integer categoria, String box) {
        return eventos.registrar(new EventoRecibido(
                "EV-" + ++numeroEvento,
                pacienteId,
                tipo,
                Instant.parse("2026-12-16T" + hora + ":00-03:00"),
                categoria,
                box));
    }

    public void enEspera(String pacienteId, String hora, int categoria) {
        evento(pacienteId, "llegada", hora, null, null);
        evento(pacienteId, "triage", hora, categoria, null);
    }

    public PedidoBox pedir(String pacienteId) {
        return solicitudes.pedir(pacienteId);
    }

    public SolicitudBox solicitud(String pacienteId) {
        return repository.findSolicitud(pacienteId).orElseThrow();
    }

    /** Procesa hasta que no quede trabajo disponible ahora. */
    public void procesarTodo() {
        ProcesadorSolicitudes procesador = procesador();
        while (procesador.procesarSiguiente()) {
            // siguiente
        }
    }
}
