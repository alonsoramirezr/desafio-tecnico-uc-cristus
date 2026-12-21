package cl.urgencia.domain.ports.out;

import java.time.Duration;

/** Detiene el procesador entre intentos. Las pruebas la reemplazan para simular horas en milisegundos. */
public interface EsperaPort {

    void esperar(Duration duracion);
}
