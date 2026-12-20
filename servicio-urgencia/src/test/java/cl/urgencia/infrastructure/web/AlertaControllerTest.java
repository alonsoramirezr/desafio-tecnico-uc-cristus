package cl.urgencia.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** Las alertas por HTTP, con los eventos entregados (spec del slice 4). Cada prueba parte sin alertas. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class AlertaControllerTest {

    private static final Path EVENTOS = Path.of("../05_urgencia/eventos.jsonl");
    private static final JsonMapper JSON = new JsonMapper();

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinEventosNoHayAlertas() throws Exception {
        consultar("/api/v1/alertas")
                .andExpect(status().isOk())
                .andExpect(content().json("{\"alertas\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void e8LaQuintaPersonaEnC3GeneraUnaAlertaVisible() throws Exception {
        enviarHasta("2026-12-16T07:14");

        consultar("/api/v1/alertas")
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"alertas": [
                          {"tipo": "SATURACION", "hora": "2026-12-16T07:14:00-03:00",
                           "detalle": "5 personas en espera en C3",
                           "paciente_ids": ["PAC-201", "PAC-204", "PAC-211", "PAC-212", "PAC-213"]}
                        ]}""", JsonCompareMode.STRICT));
    }

    @Test
    void e9HastaLas12HayCuatroAlertas() throws Exception {
        enviarHasta("2026-12-16T12:00");

        consultar("/api/v1/alertas?tipo=SATURACION")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertas[*].hora")
                        .value(Matchers.contains(
                                "2026-12-16T07:14:00-03:00",
                                "2026-12-16T08:18:00-03:00",
                                "2026-12-16T10:06:00-03:00",
                                "2026-12-16T11:08:00-03:00")))
                .andExpect(jsonPath("$.alertas[3].paciente_ids")
                        .value(Matchers.contains("PAC-207", "PAC-104", "PAC-239", "PAC-101", "PAC-241")));
    }

    @Test
    void unTipoQueNoExisteSeRechaza() throws Exception {
        consultar("/api/v1/alertas?tipo=saturacion")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"motivo": "el tipo de alerta no existe", "codigo": "TIPO_ALERTA_DESCONOCIDO"}""", JsonCompareMode.STRICT));
        consultar("/api/v1/alertas?tipo=")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("TIPO_ALERTA_DESCONOCIDO"));
    }

    /** Envía, en el orden del archivo, los eventos con hora hasta el corte indicado. */
    private void enviarHasta(String corte) throws Exception {
        for (String evento : Files.readAllLines(EVENTOS)) {
            if (JSON.readTree(evento).get("fecha_hora").asString().compareTo(corte) <= 0) {
                mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(evento));
            }
        }
    }

    private ResultActions consultar(String ruta) throws Exception {
        return mockMvc.perform(get(ruta));
    }
}
