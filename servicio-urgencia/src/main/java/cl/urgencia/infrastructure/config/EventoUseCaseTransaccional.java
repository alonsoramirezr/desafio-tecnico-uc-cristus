package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.ports.in.EventoUseCase;
import java.util.List;
import org.springframework.transaction.support.TransactionTemplate;

/** Procesa cada evento en una sola transacción: si algo falla, no queda nada a medias (plan.md, sección 6). */
public class EventoUseCaseTransaccional implements EventoUseCase {

    private final EventoUseCase eventoUseCase;
    private final TransactionTemplate transactionTemplate;

    public EventoUseCaseTransaccional(EventoUseCase eventoUseCase, TransactionTemplate transactionTemplate) {
        this.eventoUseCase = eventoUseCase;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public Registro registrar(EventoRecibido evento) {
        return transactionTemplate.execute(status -> eventoUseCase.registrar(evento));
    }

    @Override
    public Registro rechazar(EventoRecibido evento, String motivo, String codigo) {
        return transactionTemplate.execute(status -> eventoUseCase.rechazar(evento, motivo, codigo));
    }

    @Override
    public List<EventoRegistrado> listarRechazos() {
        return eventoUseCase.listarRechazos();
    }
}
