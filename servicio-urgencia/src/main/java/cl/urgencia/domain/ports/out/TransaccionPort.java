package cl.urgencia.domain.ports.out;

import java.util.function.Supplier;

/** Ejecuta un trabajo en una transacción propia. El procesador nunca llama a camas dentro de una (plan.md, sección 6). */
public interface TransaccionPort {

    <T> T ejecutar(Supplier<T> trabajo);
}
