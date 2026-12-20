package cl.urgencia.infrastructure.revision;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Sin eventos nuevos, el jefe de turno igual se entera de atrasos y escalamientos (D7 y E2). Se puede apagar para que las
 * pruebas decidan cuándo revisar.
 */
@Component
@ConditionalOnProperty(name = "urgencia.revision.activa", havingValue = "true", matchIfMissing = true)
public class RevisionPeriodica {

    private static final Logger log = LoggerFactory.getLogger(RevisionPeriodica.class);

    private final RevisionUseCase revisionUseCase;

    public RevisionPeriodica(RevisionUseCase revisionUseCase) {
        this.revisionUseCase = revisionUseCase;
    }

    @Scheduled(fixedDelayString = "${urgencia.revision.cada}", initialDelayString = "${urgencia.revision.cada}")
    public void revisar() {
        for (Alerta alerta : revisionUseCase.revisar()) {
            log.warn(
                    "alerta={} origen=REVISION personas={} hora={}",
                    alerta.tipo(),
                    alerta.pacienteIds(),
                    alerta.hora());
        }
    }
}
