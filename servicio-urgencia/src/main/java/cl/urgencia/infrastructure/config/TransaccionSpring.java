package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.ports.out.TransaccionPort;
import java.util.function.Supplier;
import org.springframework.transaction.support.TransactionTemplate;

public class TransaccionSpring implements TransaccionPort {

    private final TransactionTemplate transactionTemplate;

    public TransaccionSpring(TransactionTemplate transactionTemplate) {
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public <T> T ejecutar(Supplier<T> trabajo) {
        return transactionTemplate.execute(status -> trabajo.get());
    }
}
