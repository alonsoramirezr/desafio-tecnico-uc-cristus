package cl.urgencia.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.domain.service.EventoServiceImpl;
import cl.urgencia.infrastructure.config.EventoUseCaseTransaccional;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Un evento se aplica completo y una sola vez, aunque llegue repetido o en simultáneo (T12, FR3, C4 y CA3). */
@SpringBootTest
@AutoConfigureMockMvc
class TransaccionTest extends PruebaConPostgres {

    private static final String LLEGADA = """
            {"event_id": "EV-1", "paciente_id": "PAC-1", "tipo": "llegada", "fecha_hora": "2026-12-16T09:00"}""";
    private static final String TRIAGE = """
            {"event_id": "EV-2", "paciente_id": "PAC-1", "tipo": "triage", "fecha_hora": "2026-12-16T09:05",
             "categoria": 3}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoSpyBean
    private UrgenciaRepositoryPort urgenciaRepositoryPort;

    @Autowired
    private TiemposObjetivo tiemposObjetivo;

    @Autowired
    private ReglaSaturacion reglaSaturacion;

    @Autowired
    private RelojUrgenciaPort relojUrgencia;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void elMismoEventoDosVecesDejaElMismoEstado() throws Exception {
        assertThat(enviar(LLEGADA)).isEqualTo(201);
        assertThat(enviar(TRIAGE)).isEqualTo(201);
        String estado = estado();

        assertThat(enviar(TRIAGE)).isEqualTo(200);
        assertThat(enviar(LLEGADA)).isEqualTo(200);

        assertThat(estado()).isEqualTo(estado);
    }

    @Test
    void elMismoEventoEnSimultaneoSeAplicaUnaSolaVez() throws Exception {
        enviar(LLEGADA);
        List<Callable<Integer>> envios = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            envios.add(() -> enviar(TRIAGE));
        }

        List<Integer> codigos = new ArrayList<>();
        try (ExecutorService hilos = Executors.newFixedThreadPool(8)) {
            for (Future<Integer> codigo : hilos.invokeAll(envios)) {
                codigos.add(codigo.get());
            }
        }

        Map<Integer, Long> porCodigo =
                codigos.stream().collect(Collectors.groupingBy(codigo -> codigo, Collectors.counting()));
        assertThat(porCodigo).isEqualTo(Map.of(201, 1L, 200, 7L));
        assertThat(contar("evento")).isEqualTo(2);
        assertThat(jdbcTemplate.queryForObject("select orden_triage from persona", Long.class))
                .isEqualTo(1L);
    }

    /** Cada copia tiene su propio synchronized: solo el bloqueo de la base las ordena (C4). */
    @Test
    void dosCopiasDelServicioNoAplicanDosVecesElMismoEvento() throws Exception {
        enviar(LLEGADA);
        List<EventoUseCase> copias = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            copias.add(new EventoUseCaseTransaccional(
                    new EventoServiceImpl(urgenciaRepositoryPort, tiemposObjetivo, reglaSaturacion, relojUrgencia),
                    new TransactionTemplate(transactionManager)));
        }
        EventoRecibido triage =
                new EventoRecibido("EV-2", "PAC-1", "triage", Instant.parse("2026-12-16T12:05:00Z"), 3, null);

        List<Registro> registros = new ArrayList<>();
        try (ExecutorService hilos = Executors.newFixedThreadPool(copias.size())) {
            List<Future<Registro>> envios = new ArrayList<>();
            for (EventoUseCase copia : copias) {
                envios.add(hilos.submit(() -> copia.registrar(triage)));
            }
            for (Future<Registro> envio : envios) {
                registros.add(envio.get());
            }
        }

        assertThat(registros).filteredOn(registro -> !registro.duplicado()).hasSize(1);
        assertThat(contar("evento")).isEqualTo(2);
    }

    @Test
    void unErrorAMitadDeEventoNoGuardaNada() throws Exception {
        enviar(LLEGADA);
        String antes = estado();
        doThrow(new IllegalStateException("falla simulada"))
                .when(urgenciaRepositoryPort)
                .saveHistorial(any(EntradaHistorial.class));

        assertThat(enviar(TRIAGE)).isEqualTo(500);

        assertThat(estado()).isEqualTo(antes);
    }

    private int enviar(String evento) throws Exception {
        return mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evento))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    /** Todo lo guardado, como texto, para comparar antes y después. */
    private String estado() {
        return jdbcTemplate.queryForList("select * from persona").toString()
                + jdbcTemplate.queryForList("select event_id, codigo from evento order by orden")
                + jdbcTemplate.queryForList("select * from historial order by id")
                + jdbcTemplate.queryForList("select * from alerta order by id")
                + jdbcTemplate.queryForList("select * from control");
    }

    private int contar(String tabla) {
        return jdbcTemplate.queryForObject("select count(*) from " + tabla, Integer.class);
    }
}
