package cl.urgencia.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** El registro de una persona por HTTP (T17c, FR26 y D43). */
@SpringBootTest
@AutoConfigureMockMvc
class PersonaControllerTest extends PruebaConPostgres {

    private static final Path EVENTOS = Path.of("../05_urgencia/eventos.jsonl");
    private static final JsonMapper JSON = new JsonMapper();

    @Autowired
    private MockMvc mockMvc;

    /**
     * Con el reloj de eventos, el atraso se detecta a las 09:02 y el escalamiento a las 11:08. BOX-8 seguía ocupado por PAC-230,
     * y el duplicado de EV-0141 no se anota.
     */
    @Test
    void muestraTodosLosCambiosDePac104ConSuEscalamiento() throws Exception {
        enviarHasta("2026-12-16T12:00");

        mockMvc.perform(get("/api/v1/personas/PAC-104/registro"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"paciente_id": "PAC-104", "entradas": [
                          {"hora": "2026-12-16T06:55:00-03:00", "tipo": "CAMBIO_ESTADO",
                           "detalle": "llegada: LLEGO", "event_id": "EV-0021"},
                          {"hora": "2026-12-16T07:00:00-03:00", "tipo": "CAMBIO_ESTADO",
                           "detalle": "triage C4: EN_ESPERA", "event_id": "EV-0024"},
                          {"hora": "2026-12-16T09:02:00-03:00", "tipo": "ALERTA",
                           "detalle": "PAC-104 espera 122 min > objetivo 120 min de C4", "event_id": null},
                          {"hora": "2026-12-16T11:08:00-03:00", "tipo": "ESCALAMIENTO",
                           "detalle": "escalada de C4 a C3: espera 248 min > 2 x 120 min", "event_id": null},
                          {"hora": "2026-12-16T11:20:00-03:00", "tipo": "CAMBIO_ESTADO",
                           "detalle": "inicio_atencion en BOX-8: EN_ATENCION", "event_id": "EV-0141"},
                          {"hora": "2026-12-16T11:20:00-03:00", "tipo": "ADVERTENCIA",
                           "detalle": "BOX-8 está ocupado por PAC-230", "event_id": "EV-0141"}
                        ]}""", JsonCompareMode.STRICT));
    }

    @Test
    void unaPersonaSinRegistroResponde404() throws Exception {
        mockMvc.perform(get("/api/v1/personas/PAC-999/registro"))
                .andExpect(status().isNotFound())
                .andExpect(content().json("""
                        {"motivo": "la persona no tiene registro", "codigo": "PERSONA_NO_ENCONTRADA"}""", JsonCompareMode.STRICT));
    }

    @Test
    void unCodigoInvalidoResponde400() throws Exception {
        mockMvc.perform(get("/api/v1/personas/" + "P".repeat(51) + "/registro"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"codigo": "PACIENTE_ID_INVALIDO"}"""));
        mockMvc.perform(get("/api/v1/personas/PAC_1/registro")).andExpect(status().isBadRequest());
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
}
