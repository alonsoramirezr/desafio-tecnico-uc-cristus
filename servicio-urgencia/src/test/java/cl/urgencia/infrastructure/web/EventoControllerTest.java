package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Cada prueba usa su propia persona, porque comparten el mismo servicio. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class EventoControllerTest extends PruebaConPostgres {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void aceptaUnaLlegadaYSuTriage(CapturedOutput log) throws Exception {
        enviar(evento("EV-1", "PAC-1", "llegada"))
                .andExpect(status().isCreated())
                .andExpect(content().json("{\"event_id\":\"EV-1\",\"resultado\":\"aceptado\"}"))
                .andExpect(jsonPath("$.motivo").doesNotExist());
        enviar(triage("EV-2", "PAC-1", "3")).andExpect(status().isCreated());

        assertThat(log).contains("evento=EV-1 paciente=PAC-1 resultado=ACEPTADO");
    }

    @Test
    void rechazaUnTriageSinLlegada(CapturedOutput log) throws Exception {
        enviar(triage("EV-3", "PAC-3", "3"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.event_id").value("EV-3"))
                .andExpect(jsonPath("$.resultado").value("rechazado"))
                .andExpect(jsonPath("$.motivo").value("PAC-3 no tiene una llegada registrada"))
                .andExpect(jsonPath("$.codigo").value("TRIAGE_SIN_LLEGADA"));

        assertThat(log).contains("evento=EV-3 paciente=PAC-3 resultado=RECHAZADO codigo=TRIAGE_SIN_LLEGADA");
    }

    @Test
    void unRepetidoResponde200(CapturedOutput log) throws Exception {
        enviar(evento("EV-20", "PAC-20", "llegada")).andExpect(status().isCreated());

        // La misma hora, escrita con su zona.
        enviar(evento("EV-20", "PAC-20", "llegada").replace("06:00", "06:00:00-03:00"))
                .andExpect(status().isOk())
                .andExpect(content()
                        .json(
                                "{\"event_id\":\"EV-20\",\"resultado\":\"duplicado\",\"resultado_original\":\"aceptado\"}",
                                JsonCompareMode.STRICT));

        assertThat(log).contains("evento=EV-20 paciente=PAC-20 resultado=DUPLICADO original=ACEPTADO");
    }

    @Test
    void unRepetidoDeUnRechazoIndicaElMotivoOriginal() throws Exception {
        enviar(evento("EV-21", "PAC-21", "alta")).andExpect(status().isUnprocessableContent());

        enviar(evento("EV-21", "PAC-21", "alta"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                                {"event_id":"EV-21","resultado":"duplicado","resultado_original":"rechazado",
                                 "motivo":"PAC-21 no está en atención","codigo":"EGRESO_SIN_ATENCION"}""", JsonCompareMode.STRICT));
    }

    @Test
    void rechazaUnEventIdReutilizado() throws Exception {
        enviar(evento("EV-22", "PAC-22", "llegada")).andExpect(status().isCreated());

        enviar(evento("EV-22", "PAC-23", "llegada"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EVENT_ID_REUTILIZADO"));
    }

    @Test
    void corregirUnEventoInvalidoExigeOtroEventId() throws Exception {
        String invalido = evento("EV-24", "PAC 24", "llegada");
        enviar(invalido)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("DATO_INVALIDO"));
        enviar(invalido)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultado_original").value("rechazado"));

        enviar(evento("EV-24", "PAC-24", "llegada"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EVENT_ID_REUTILIZADO"));
        enviar(evento("EV-25", "PAC-24", "llegada")).andExpect(status().isCreated());
    }

    @Test
    void unaHoraInvalidaTambienSeReconoceAlRepetirse() throws Exception {
        String invalido = evento("EV-26", "PAC-26", "llegada").replace("2026-12-16T06:00", "ayer");
        enviar(invalido).andExpect(status().isUnprocessableContent());

        enviar(invalido)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value("FECHA_HORA_INVALIDA"));
    }

    @Test
    void rechazaUnAltaSinAtencion() throws Exception {
        enviar(evento("EV-4", "PAC-4", "alta"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("EGRESO_SIN_ATENCION"));
    }

    @Test
    void rechazaUnaHoraInvalida() throws Exception {
        enviar(evento("EV-5", "PAC-5", "llegada").replace("2026-12-16T06:00", "ayer"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("FECHA_HORA_INVALIDA"));
    }

    @Test
    void rechazaUnDatoFaltanteIndicandoCualEs() throws Exception {
        enviar("{\"event_id\":\"EV-6\",\"tipo\":\"llegada\",\"fecha_hora\":\"2026-12-16T06:00\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.event_id").value("EV-6"))
                .andExpect(jsonPath("$.motivo").value("paciente_id es obligatorio"))
                .andExpect(jsonPath("$.codigo").value("DATO_INVALIDO"));
    }

    @Test
    void noRepiteUnCodigoInvalidoEnLaRespuestaNiEnElLog(CapturedOutput log) throws Exception {
        enviar(evento("<script>", "PAC-7", "llegada"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().string(not(containsString("script"))));

        assertThat(log).doesNotContain("script");
    }

    @ParameterizedTest
    @CsvSource({"'\"3\"', categoria", "3.5, categoria", "99999999999999999999, categoria", "[], categoria"})
    void rechazaUnValorDeOtroTipo(String categoria, String campo) throws Exception {
        enviar(triage("EV-8", "PAC-8", categoria))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.motivo").value(campo + " tiene un valor de otro tipo"))
                .andExpect(jsonPath("$.codigo").value("TIPO_DE_DATO_INVALIDO"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "hola", "{", "{\"event_id\": \"EV-9\"", "{\"categoria\": 3x}"})
    void respondeError400SiNoEsJson(String texto) throws Exception {
        enviar(texto)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("JSON_INVALIDO"));
    }

    @Test
    void aceptaHasta10KbYRechazaMas() throws Exception {
        String evento = evento("EV-10", "PAC-10", "llegada");

        enviar(rellenar(evento, 10 * 1024 + 1))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.codigo").value("PETICION_DEMASIADO_GRANDE"));
        enviar(rellenar(evento, 10 * 1024)).andExpect(status().isCreated());
    }

    @Test
    void losErroresPropiosDeHttpConservanSuCodigo() throws Exception {
        mockMvc.perform(get("/no-existe")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/eventos")).andExpect(status().isMethodNotAllowed());
        mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("hola"))
                .andExpect(status().isUnsupportedMediaType());
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String evento(String eventId, String pacienteId, String tipo) {
        return """
                {"event_id":"%s","paciente_id":"%s","tipo":"%s","fecha_hora":"2026-12-16T06:00"}""".formatted(eventId, pacienteId, tipo);
    }

    private static String triage(String eventId, String pacienteId, String categoria) {
        return evento(eventId, pacienteId, "triage").replace("}", ",\"categoria\":" + categoria + "}");
    }

    /** Agrega espacios dentro del JSON hasta alcanzar el tamaño pedido. */
    private static String rellenar(String json, int bytes) {
        return json.replace("}", " ".repeat(bytes - json.length()) + "}");
    }
}
