package cl.urgencia.infrastructure.procesador;

import cl.urgencia.domain.ports.in.ProcesadorUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Atiende las solicitudes de box en segundo plano, sin bloquear eventos ni consultas (FR19). Un solo hilo por
 * instancia; entre instancias, el bloqueo de la fila de control hace que vayan de a una (D20). Se puede apagar para que
 * las pruebas decidan cuándo procesar.
 */
@Component
@ConditionalOnProperty(name = "urgencia.camas.procesador.activo", havingValue = "true", matchIfMissing = true)
public class ProcesadorPeriodico {

    private static final Logger log = LoggerFactory.getLogger(ProcesadorPeriodico.class);

    private final ProcesadorUseCase procesadorUseCase;

    public ProcesadorPeriodico(ProcesadorUseCase procesadorUseCase) {
        this.procesadorUseCase = procesadorUseCase;
    }

    /** Sigue mientras haya trabajo; si una vuelta falla, la siguiente lo retoma con la misma clave. */
    @Scheduled(fixedDelayString = "${urgencia.camas.procesador.cada}")
    public void procesar() {
        try {
            while (procesadorUseCase.procesarSiguiente()) {
                // siguiente trabajo
            }
        } catch (RuntimeException e) {
            log.error("procesador=CAMAS resultado=ERROR tipo={}", e.getClass().getSimpleName());
        }
    }
}
