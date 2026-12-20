package cl.urgencia.infrastructure.avisos;

import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.ports.in.AvisoUseCase;
import cl.urgencia.infrastructure.web.dto.AvisoResponse;
import java.io.IOException;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Las conexiones abiertas de avisos en vivo (FR32). Cada segundo lee de la base los avisos nuevos, así funciona con varias
 * copias del servicio y cada conexión retoma donde quedó (G3). Todo envío ocurre en las tareas programadas, que corren
 * de a una, así que dos envíos nunca se mezclan en la misma conexión.
 */
@Component
public class AvisosEnVivo {

    private static final Logger log = LoggerFactory.getLogger(AvisosEnVivo.class);
    private static final long SIN_LIMITE_DE_TIEMPO = 0L;

    private final AvisoUseCase avisoUseCase;
    private final ZoneId zonaHoraria;
    private final List<Conexion> conexiones = new CopyOnWriteArrayList<>();

    public AvisosEnVivo(AvisoUseCase avisoUseCase, @Value("${urgencia.zona-horaria}") ZoneId zonaHoraria) {
        this.avisoUseCase = avisoUseCase;
        this.zonaHoraria = zonaHoraria;
    }

    /**
     * Sin el último aviso recibido, parte desde ahora: los anteriores están en la lista de alertas (D44). El comentario
     * inicial hace que el cliente sepa al instante que quedó conectado, sin esperar el primer aviso o latido. Se envía
     * antes de agregar la conexión, así ninguna tarea programada escribe en ella al mismo tiempo.
     */
    public SseEmitter conectar(Long ultimoRecibido) {
        long desde = ultimoRecibido != null ? ultimoRecibido : avisoUseCase.ultimoId();
        SseEmitter emitter = new SseEmitter(SIN_LIMITE_DE_TIEMPO);
        Conexion conexion = new Conexion(emitter, desde);
        emitter.onCompletion(() -> conexiones.remove(conexion));
        emitter.onTimeout(() -> conexiones.remove(conexion));
        emitter.onError(error -> conexiones.remove(conexion));
        if (!enviar(conexion, SseEmitter.event().comment("conectado"))) {
            return emitter;
        }
        conexiones.add(conexion);
        log.info("avisos=CONECTADO desde={} conexiones={}", desde, conexiones.size());
        return emitter;
    }

    /** Una sola consulta para todas las conexiones, desde la más atrasada. */
    @Scheduled(fixedDelayString = "${urgencia.avisos.cada}")
    public void enviarNuevos() {
        if (conexiones.isEmpty()) {
            return;
        }
        long desde = conexiones.stream().mapToLong(Conexion::ultimoId).min().orElseThrow();
        List<AvisoEmitido> nuevos = avisoUseCase.despuesDe(desde);
        for (Conexion conexion : conexiones) {
            for (AvisoEmitido emitido : nuevos) {
                if (emitido.id() > conexion.ultimoId() && enviar(conexion, evento(emitido))) {
                    conexion.recibio(emitido.id());
                }
            }
        }
    }

    /** Detecta conexiones muertas y evita que un intermediario corte una conexión sin avisos (D45). */
    @Scheduled(fixedRateString = "${urgencia.avisos.latido}", initialDelayString = "${urgencia.avisos.latido}")
    public void latir() {
        for (Conexion conexion : conexiones) {
            enviar(conexion, SseEmitter.event().comment("latido"));
        }
    }

    /** Cierra las conexiones para que el servicio pueda apagarse sin esperarlas. */
    @EventListener(ContextClosedEvent.class)
    public void cerrar() {
        for (Conexion conexion : conexiones) {
            conexion.emitter().complete();
        }
        conexiones.clear();
    }

    private SseEmitter.SseEventBuilder evento(AvisoEmitido emitido) {
        return SseEmitter.event()
                .id(String.valueOf(emitido.id()))
                .name("aviso")
                .data(AvisoResponse.from(emitido.aviso(), zonaHoraria), MediaType.APPLICATION_JSON);
    }

    private boolean enviar(Conexion conexion, SseEmitter.SseEventBuilder evento) {
        try {
            conexion.emitter().send(evento);
            return true;
        } catch (IOException | IllegalStateException e) {
            conexiones.remove(conexion);
            log.info("avisos=DESCONECTADO conexiones={}", conexiones.size());
            return false;
        }
    }

    /** Una conexión abierta y el número del último aviso que recibió. */
    private static final class Conexion {

        private final SseEmitter emitter;
        private volatile long ultimoId;

        private Conexion(SseEmitter emitter, long ultimoId) {
            this.emitter = emitter;
            this.ultimoId = ultimoId;
        }

        private SseEmitter emitter() {
            return emitter;
        }

        private long ultimoId() {
            return ultimoId;
        }

        private void recibio(long id) {
            this.ultimoId = id;
        }
    }
}
