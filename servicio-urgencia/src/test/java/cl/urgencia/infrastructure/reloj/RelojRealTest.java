package cl.urgencia.infrastructure.reloj;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.RelojAjustable;
import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Con la hora real, sin eventos nuevos, al avanzar el reloj aparecen la alerta y el escalamiento (T15, D7 y E1). */
@SpringBootTest(properties = "urgencia.reloj.modo=real")
@AutoConfigureMockMvc
class RelojRealTest extends PruebaConPostgres {

    private static final Instant INICIO = Instant.parse("2026-12-16T12:00:00Z"); // 09:00 en Chile

    @TestConfiguration
    static class ConRelojAjustable {
        @Bean
        @Primary
        RelojAjustable relojAjustable() {
            return new RelojAjustable(INICIO);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RelojAjustable reloj;

    @Autowired
    private Clock clock;

    @Autowired
    private RevisionUseCase revisionUseCase;

    @Autowired
    private UrgenciaRepositoryPort urgenciaRepositoryPort;

    @BeforeEach
    void volverAlInicio() {
        reloj.avanzar(Duration.between(reloj.instant(), INICIO));
    }

    @Test
    void elServicioUsaElRelojDeLaPrueba() {
        assertThat(clock).isSameAs(reloj);
    }

    @Test
    void sinEventosNuevosAparecenLaAlertaYElEscalamiento() throws Exception {
        enviar("EV-1", "llegada", "2026-12-16T09:00").andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"event_id": "EV-2", "paciente_id": "PAC-1", "tipo": "triage",
                         "fecha_hora": "2026-12-16T09:00", "categoria": 3}"""))
                .andExpect(status().isCreated());

        reloj.avanzar(Duration.ofMinutes(60));
        assertThat(revisionUseCase.revisar()).isEmpty();
        reloj.avanzar(Duration.ofMinutes(1));
        assertThat(revisionUseCase.revisar()).extracting(Alerta::tipo).containsExactly(TipoAlerta.TIEMPO_EXCEDIDO);
        reloj.avanzar(Duration.ofMinutes(60));
        assertThat(revisionUseCase.revisar()).isEmpty();

        assertThat(urgenciaRepositoryPort.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo)
                .containsOnlyOnce(TipoEntrada.ALERTA, TipoEntrada.ESCALAMIENTO);
        mockMvc.perform(get("/api/v1/cola"))
                .andExpect(jsonPath("$.instante").value("2026-12-16T11:01:00-03:00"))
                .andExpect(jsonPath("$.personas[0].categoria_efectiva").value(2))
                .andExpect(jsonPath("$.personas[0].espera_min").value(121));
    }

    @Test
    void seRechazaUnEventoMasDe5MinutosDespuesDeLaHoraReal() throws Exception {
        enviar("EV-1", "llegada", "2026-12-16T09:05").andExpect(status().isCreated());
        enviar("EV-2", "llegada", "2026-12-16T09:06")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("FECHA_HORA_FUTURA"));
    }

    private ResultActions enviar(String eventId, String tipo, String fechaHora) throws Exception {
        return mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"event_id": "%s", "paciente_id": "PAC-1", "tipo": "%s", "fecha_hora": "%s"}""".formatted(
                                eventId, tipo, fechaHora)));
    }
}
