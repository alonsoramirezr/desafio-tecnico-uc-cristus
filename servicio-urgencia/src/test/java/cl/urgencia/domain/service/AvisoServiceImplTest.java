package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** De dónde parte y cómo retoma una conexión en vivo (G3 y D44). */
class AvisoServiceImplTest {

    private static final Aviso PRIMERO =
            Aviso.de(Alerta.saturacion(Instant.parse("2026-12-16T10:14:00Z"), List.of("PAC-1")));
    private static final Aviso SEGUNDO =
            Aviso.de(Alerta.saturacion(Instant.parse("2026-12-16T11:18:00Z"), List.of("PAC-2")));

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final AvisoServiceImpl service = new AvisoServiceImpl(repository);

    @Test
    void sinAvisosElUltimoEsCero() {
        assertThat(service.ultimoId()).isZero();
        assertThat(service.despuesDe(0)).isEmpty();
    }

    @Test
    void entregaSoloLosPosterioresAlUltimoRecibido() {
        repository.saveAviso(PRIMERO);
        repository.saveAviso(SEGUNDO);

        assertThat(service.ultimoId()).isEqualTo(2);
        assertThat(service.despuesDe(0)).containsExactly(new AvisoEmitido(1, PRIMERO), new AvisoEmitido(2, SEGUNDO));
        assertThat(service.despuesDe(1)).containsExactly(new AvisoEmitido(2, SEGUNDO));
        assertThat(service.despuesDe(2)).isEmpty();
    }
}
