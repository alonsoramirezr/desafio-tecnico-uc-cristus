package cl.urgencia.infrastructure.camas;

import cl.urgencia.domain.ports.out.EsperaPort;
import java.time.Duration;

public class EsperaReal implements EsperaPort {

    @Override
    public void esperar(Duration duracion) {
        try {
            Thread.sleep(duracion);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
