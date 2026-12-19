package cl.urgencia.infrastructure.web;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Cada prueba parte sin eventos. */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_EACH_TEST_METHOD)
class RechazoControllerTest {

    private static final Path EVENTOS = Path.of("../05_urgencia/eventos.jsonl");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinRechazosLaListaEstaVacia() throws Exception {
        enviar(evento("EV-1", "PAC-1", "llegada")).andExpect(status().isCreated());

        consultar().andExpect(status().isOk()).andExpect(content().json("{\"rechazos\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void ca4UnAltaAntesDelTriageQuedaInformadaUnaSolaVez() throws Exception {
        enviar(evento("EV-9001", "PAC-240", "alta")).andExpect(status().isUnprocessableContent());
        enviar(evento("EV-9001", "PAC-240", "alta")).andExpect(status().isOk());

        consultar().andExpect(content().json("""
                {"rechazos": [{
                  "event_id": "EV-9001", "paciente_id": "PAC-240", "tipo": "alta",
                  "fecha_hora": "2026-12-16T09:00:00-03:00",
                  "motivo": "PAC-240 no está en atención", "codigo": "EGRESO_SIN_ATENCION"}]}""", JsonCompareMode.STRICT));
    }

    @Test
    void noMuestraLosValoresInvalidos() throws Exception {
        enviar(evento("EV-1", "<script>", "llegada").replace("2026-12-16T09:00", "ayer"));
        enviar(evento("EV-2", "PAC-2", "<script>"));
        enviar(evento("EV-2", "PAC-3", "<script>")); // reutiliza el event_id

        consultar().andExpect(content().json("""
                {"rechazos": [
                  {"event_id": "EV-1", "paciente_id": null, "tipo": "llegada", "fecha_hora": null,
                   "motivo": "paciente_id debe tener de 1 a 50 letras, números o guiones", "codigo": "DATO_INVALIDO"},
                  {"event_id": "EV-2", "paciente_id": "PAC-2", "tipo": null, "fecha_hora": "2026-12-16T09:00:00-03:00",
                   "motivo": "el tipo de evento no existe", "codigo": "TIPO_DESCONOCIDO"},
                  {"event_id": "EV-2", "paciente_id": "PAC-3", "tipo": null, "fecha_hora": "2026-12-16T09:00:00-03:00",
                   "motivo": "EV-2 ya se usó con otros datos", "codigo": "EVENT_ID_REUTILIZADO"}]}""", JsonCompareMode.STRICT));
    }

    @Test
    void unValorDeOtroTipoSeListaSoloConSuMotivo() throws Exception {
        enviar(evento("EV-1", "PAC-1", "triage").replace("}", ",\"categoria\":\"3\"}"))
                .andExpect(status().isUnprocessableContent());

        consultar().andExpect(content().json("""
                {"rechazos": [{
                  "event_id": null, "paciente_id": null, "tipo": null, "fecha_hora": null,
                  "motivo": "categoria tiene un valor de otro tipo", "codigo": "TIPO_DE_DATO_INVALIDO"}]}""", JsonCompareMode.STRICT));
    }

    @Test
    void loQueNoEsJsonNoSeLista() throws Exception {
        enviar("hola").andExpect(status().isBadRequest());

        consultar().andExpect(jsonPath("$.rechazos").isEmpty());
    }

    @Test
    void elDiaCompletoTieneExactamenteLosRechazosEsperados() throws Exception {
        List<String> eventos = Files.readAllLines(EVENTOS);
        for (String evento : eventos) {
            enviar(evento);
        }

        consultar()
                .andExpect(jsonPath("$.rechazos[*].event_id", contains("EV-9001", "EV-9003", "EV-9004", "EV-0111")))
                .andExpect(jsonPath(
                        "$.rechazos[*].codigo",
                        contains(
                                "EGRESO_SIN_ATENCION", "INICIO_SIN_TRIAGE", "TRIAGE_SIN_LLEGADA", "LLEGADA_REPETIDA")));
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions consultar() throws Exception {
        return mockMvc.perform(get("/api/v1/rechazos"));
    }

    private static String evento(String eventId, String pacienteId, String tipo) {
        return """
                {"event_id":"%s","paciente_id":"%s","tipo":"%s","fecha_hora":"2026-12-16T09:00"}""".formatted(eventId, pacienteId, tipo);
    }
}
