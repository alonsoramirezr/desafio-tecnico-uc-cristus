package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import java.util.List;
import org.springframework.transaction.support.TransactionTemplate;

/** La revisión toma el mismo bloqueo que los eventos, así que nunca se cruza con uno (C4). */
public class RevisionUseCaseTransaccional implements RevisionUseCase {

    private final RevisionUseCase revisionUseCase;
    private final TransactionTemplate transactionTemplate;

    public RevisionUseCaseTransaccional(RevisionUseCase revisionUseCase, TransactionTemplate transactionTemplate) {
        this.revisionUseCase = revisionUseCase;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public List<Alerta> revisar() {
        return transactionTemplate.execute(status -> revisionUseCase.revisar());
    }
}
