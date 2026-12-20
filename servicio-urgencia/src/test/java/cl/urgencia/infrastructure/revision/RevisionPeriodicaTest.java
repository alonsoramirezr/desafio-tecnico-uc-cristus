package cl.urgencia.infrastructure.revision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.RelojAjustable;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** La revisión corre sola, sin que nadie la llame (D7 y E2). Aquí cada 100 ms en vez de 30 s. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(
        properties = {"urgencia.revision.activa=true", "urgencia.revision.cada=100ms", "urgencia.reloj.modo=real"})
class RevisionPeriodicaTest extends PruebaConPostgres {

    @TestConfiguration
    static class ConRelojAjustable {
        @Bean
        @Primary
        RelojAjustable relojAjustable() {
            return new RelojAjustable(Instant.parse("2026-12-16T12:00:00Z"));
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RelojAjustable reloj;

    @Autowired
    private UrgenciaRepositoryPort urgenciaRepositoryPort;

    @Test
    void sinEventosNuevosLaAlertaApareceSola() throws Exception {
        String llegada = """
                {"event_id": "EV-1", "paciente_id": "PAC-1", "tipo": "llegada", "fecha_hora": "%s"}""";
        String triage = """
                {"event_id": "EV-2", "paciente_id": "PAC-1", "tipo": "triage", "fecha_hora": "%s", "categoria": 2}""";
        String ahora = reloj.instant().toString();
        mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content(llegada.formatted(ahora)));
        mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content(triage.formatted(ahora)));

        reloj.avanzar(Duration.ofMinutes(11));

        assertThat(esperarAlerta())
                .as("alerta de tiempo excedido emitida por la revisión")
                .isTrue();
    }

    private boolean esperarAlerta() throws InterruptedException {
        for (int intento = 0; intento < 50; intento++) {
            if (!urgenciaRepositoryPort
                    .findPacientesConAlerta(TipoAlerta.TIEMPO_EXCEDIDO)
                    .isEmpty()) {
                return true;
            }
            Thread.sleep(100);
        }
        return false;
    }
}
