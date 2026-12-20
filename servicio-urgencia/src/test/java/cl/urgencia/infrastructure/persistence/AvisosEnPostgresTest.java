package cl.urgencia.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** Los avisos en PostgreSQL: números correlativos y solo los posteriores al último recibido (G3 y D42). */
@SpringBootTest
class AvisosEnPostgresTest extends PruebaConPostgres {

    private static final Aviso PRIMERO =
            Aviso.de(Alerta.saturacion(Instant.parse("2026-12-16T10:14:00Z"), List.of("PAC-1", "PAC-2")));
    private static final Aviso SEGUNDO =
            Aviso.de(Alerta.saturacion(Instant.parse("2026-12-16T11:18:00Z"), List.of("PAC-3")));

    @Autowired
    private UrgenciaRepositoryPort repository;

    @Test
    void entregaSoloLosAvisosPosterioresAlNumeroIndicado() {
        assertThat(repository.findUltimoAvisoId()).isZero();

        repository.saveAviso(PRIMERO);
        repository.saveAviso(SEGUNDO);

        assertThat(repository.findUltimoAvisoId()).isEqualTo(2);
        assertThat(repository.findAvisosDespuesDe(0))
                .containsExactly(new AvisoEmitido(1, PRIMERO), new AvisoEmitido(2, SEGUNDO));
        assertThat(repository.findAvisosDespuesDe(1)).containsExactly(new AvisoEmitido(2, SEGUNDO));
        assertThat(repository.findAvisosDespuesDe(2)).isEmpty();
    }
}
