package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.domain.ports.in.ProcesadorUseCase;
import cl.urgencia.infrastructure.camas.CamasDePrueba;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Pedir y ver solicitudes (T25), la cola marcada (D59), el procesador con camas por HTTP (T26) y métricas (T30). */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AsignacionControllerTest extends PruebaConPostgres {

    private static final CamasDePrueba CAMAS = iniciarCamas();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProcesadorUseCase procesador;

    private int eventos;

    @DynamicPropertySource
    static void camas(DynamicPropertyRegistry registry) {
        registry.add("urgencia.camas.url", () -> CAMAS.url().toString());
    }

    @BeforeEach
    void reiniciarCamas() {
        CAMAS.reiniciar();
    }

    @AfterAll
    static void detenerCamas() {
        CAMAS.close();
    }

    @Test
    void pedirBoxResponde202YRepetirDevuelveLaMismaSolicitud() throws Exception {
        enEspera("PAC-1", "09:00", 3);

        pedir("PAC-1").andExpect(status().isAccepted()).andExpect(content().json("""
                        {"paciente_id": "PAC-1", "situacion": "SOLICITADA", "box": null,
                         "motivo": null, "liberacion": null}""", JsonCompareMode.STRICT));
        pedir("PAC-1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacion").value("SOLICITADA"));
        mockMvc.perform(get("/api/v1/asignaciones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.solicitudes.length()").value(1));
        assertThat(CAMAS.recibidos()).isEmpty(); // camas se llama después, en segundo plano
    }

    @Test
    void siNoEsLaSiguienteResponde409ConQuienSigue() throws Exception {
        enEspera("PAC-1", "09:00", 3);
        enEspera("PAC-2", "09:01", 2);

        pedir("PAC-1").andExpect(status().isConflict()).andExpect(content().json("""
                        {"motivo": "la siguiente persona es PAC-2", "codigo": "NO_ES_LA_SIGUIENTE",
                         "siguiente": "PAC-2"}""", JsonCompareMode.STRICT));
    }

    @Test
    void datosInvalidosResponden400() throws Exception {
        pedir("PAC 1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("PACIENTE_ID_INVALIDO"));
        mockMvc.perform(post("/api/v1/asignaciones")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/asignaciones?situacion=OTRA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("SITUACION_DESCONOCIDA"));
    }

    @Test
    void conCamasCaidoLaPersonaQuedaPendienteMarcadaEnLaColaYEnLasMetricas(CapturedOutput salida) throws Exception {
        CAMAS.responder("/asignar", 503, "{\"motivo\":\"no disponible\",\"codigo\":\"CAMAS_NO_DISPONIBLE\"}");
        enEspera("PAC-1", "09:00", 3);
        pedir("PAC-1");

        procesador.procesarSiguiente();

        mockMvc.perform(get("/api/v1/asignaciones?situacion=PENDIENTE"))
                .andExpect(jsonPath("$.solicitudes[0].paciente_id").value("PAC-1"))
                .andExpect(jsonPath("$.solicitudes[0].motivo").value("NO_RESPONDE"));
        mockMvc.perform(get("/api/v1/cola")).andExpect(content().json("""
                        {"personas": [{"paciente_id": "PAC-1",
                                       "solicitud_box": {"situacion": "PENDIENTE", "box": null}}]}"""));
        mockMvc.perform(get("/api/v1/metricas")).andExpect(content().json("""
                        {"asignar": {"intentos": 3, "reintentos": 2, "fallas": 3, "demoras_excedidas": 0,
                                     "sin_boxes": 0, "exitosos": 0},
                         "liberar": {"intentos": 0, "reintentos": 0, "fallas": 0, "demoras_excedidas": 0,
                                     "sin_boxes": 0, "exitosos": 0},
                         "consultar_estado": {"intentos": 0, "reintentos": 0, "fallas": 0,
                                              "demoras_excedidas": 0, "sin_boxes": 0, "exitosos": 0},
                         "personas_pendientes": 1, "personas_que_excedieron_objetivo": 0}""", JsonCompareMode.STRICT));
        // Filtrar el log por la persona muestra cada intento (FR38).
        assertThat(salida.getOut().lines().filter(linea -> linea.contains("paciente=PAC-1 camas")))
                .hasSize(3)
                .anyMatch(linea -> linea.contains("operacion=ASIGNAR intento=3 resultado=FALLA"));
    }

    @Test
    void laColaYLosEventosRespondenMientrasCamasDemora() throws Exception {
        CAMAS.responder("/asignar", 200, "{\"paciente_id\":\"PAC-1\",\"box\":\"BOX-4\"}", Duration.ofSeconds(2));
        enEspera("PAC-1", "09:00", 3);
        pedir("PAC-1");

        CompletableFuture<Boolean> enCurso = CompletableFuture.supplyAsync(procesador::procesarSiguiente);
        Thread.sleep(300); // la llamada a camas ya está esperando

        long inicio = System.nanoTime();
        enEspera("PAC-2", "09:05", 4);
        mockMvc.perform(get("/api/v1/cola")).andExpect(status().isOk());
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(800));
        assertThat(enCurso).isNotDone();

        enCurso.get();
        mockMvc.perform(get("/api/v1/cola"))
                .andExpect(jsonPath("$.personas[0].solicitud_box.situacion").value("ASIGNADA"))
                .andExpect(jsonPath("$.personas[0].solicitud_box.box").value("BOX-4"));
    }

    private ResultActions pedir(String pacienteId) throws Exception {
        return mockMvc.perform(post("/api/v1/asignaciones")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"paciente_id\": \"" + pacienteId + "\"}"));
    }

    private void enEspera(String pacienteId, String hora, int categoria) throws Exception {
        enviar(pacienteId, "llegada", hora, "null");
        enviar(pacienteId, "triage", hora, String.valueOf(categoria));
    }

    private void enviar(String pacienteId, String tipo, String hora, String categoria) throws Exception {
        mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"event_id": "EV-%d", "paciente_id": "%s", "tipo": "%s",
                                 "fecha_hora": "2026-12-16T%s:00", "categoria": %s, "box": null}""".formatted(++eventos, pacienteId, tipo, hora, categoria)))
                .andExpect(status().isCreated());
    }

    private static CamasDePrueba iniciarCamas() {
        try {
            return new CamasDePrueba();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
