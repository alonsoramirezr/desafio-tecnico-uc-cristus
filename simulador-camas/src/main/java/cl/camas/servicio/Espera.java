package cl.camas.servicio;

import java.time.Duration;

/** Detiene la respuesta el tiempo indicado. Las pruebas la reemplazan para no esperar. */
@FunctionalInterface
public interface Espera {

    void esperar(Duration demora);
}
