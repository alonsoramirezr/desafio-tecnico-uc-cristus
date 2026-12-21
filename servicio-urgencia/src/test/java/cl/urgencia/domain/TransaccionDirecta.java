package cl.urgencia.domain;

import cl.urgencia.domain.ports.out.TransaccionPort;
import java.util.function.Supplier;

/** Sin base de datos no hay transacción: el trabajo se ejecuta tal cual. */
public class TransaccionDirecta implements TransaccionPort {

    @Override
    public <T> T ejecutar(Supplier<T> trabajo) {
        return trabajo.get();
    }
}
