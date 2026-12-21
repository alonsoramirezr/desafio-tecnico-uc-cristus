package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * La cola por HTTP, con los eventos entregados: ejemplos de las specs de los slices 1 a 3. Cada prueba parte con la cola
 * vacía (PruebaConPostgres).
 */
@SpringBootTest
@AutoConfigureMockMvc
class ColaControllerTest extends PruebaConPostgres {

    private static final Path EVENTOS = Path.of("../05_urgencia/eventos.jsonl");
    private static final JsonMapper JSON = new JsonMapper();
    private static final JsonNode EJEMPLOS =
            JSON.readTree(Path.of("../05_urgencia/ejemplos_aceptacion.json").toFile());

    @Autowired
    private MockMvc mockMvc;

    @Test
    void sinEventosLaColaEstaVacia() throws Exception {
        consultar("/api/v1/cola")
                .andExpect(status().isOk())
                .andExpect(content().json("{\"instante\":null,\"personas\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void e1QuienSoloLlegoTodaviaNoEstaEnLaCola() throws Exception {
        aceptar("EV-0001");

        consultar("/api/v1/cola")
                .andExpect(content()
                        .json("{\"instante\":\"2026-12-16T06:00:00-03:00\",\"personas\":[]}", JsonCompareMode.STRICT));
    }

    @Test
    void e2yE3JustoElObjetivoNoExcedeYUnMinutoMasSi() throws Exception {
        aceptar("EV-0001", "EV-0005");

        consultar("/api/v1/cola?en=2026-12-16T07:12")
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"instante": "2026-12-16T07:12:00-03:00",
                         "personas": [{"paciente_id": "PAC-201", "categoria_original": 3,
                    "categoria_efectiva": 3, "escalada": false, "motivo": null,
                    "hora_llegada": "2026-12-16T06:00:00-03:00", "hora_triage": "2026-12-16T06:12:00-03:00",
                    "espera_min": 60, "excedio_objetivo": false,
                    "solicitud_box": null}]}""", JsonCompareMode.STRICT));
        consultar("/api/v1/cola?en=2026-12-16T07:13")
                .andExpect(jsonPath("$.personas[0].espera_min").value(61))
                .andExpect(jsonPath("$.personas[0].excedio_objetivo").value(true));
    }

    @Test
    void ca1YCa2QuienEsperaMasDelDobleSubeYSeExplicaPorQue() throws Exception {
        aceptar("EV-0021", "EV-0024", "EV-0103", "EV-0106", "EV-0107", "EV-0109", "EV-0115", "EV-0119");

        consultar("/api/v1/cola?en=2026-12-16T11:05").andExpect(content().json("""
                {"instante": "2026-12-16T11:05:00-03:00",
                 "personas": [
                   {"paciente_id": "PAC-103", "categoria_original": 2,
                    "categoria_efectiva": 2, "escalada": false, "motivo": null,
                    "hora_llegada": "2026-12-16T10:15:00-03:00", "hora_triage": "2026-12-16T10:20:00-03:00",
                    "espera_min": 45, "excedio_objetivo": true,
                    "solicitud_box": null},
                   {"paciente_id": "PAC-104", "categoria_original": 4,
                    "categoria_efectiva": 3, "escalada": true,
                    "motivo": "escalada de C4 a C3: espera 245 min > 2 x 120 min",
                    "hora_llegada": "2026-12-16T06:55:00-03:00", "hora_triage": "2026-12-16T07:00:00-03:00",
                    "espera_min": 245, "excedio_objetivo": true,
                    "solicitud_box": null},
                   {"paciente_id": "PAC-101", "categoria_original": 3,
                    "categoria_efectiva": 3, "escalada": false, "motivo": null,
                    "hora_llegada": "2026-12-16T09:55:00-03:00", "hora_triage": "2026-12-16T10:00:00-03:00",
                    "espera_min": 65, "excedio_objetivo": true,
                    "solicitud_box": null},
                   {"paciente_id": "PAC-102", "categoria_original": 4,
                    "categoria_efectiva": 4, "escalada": false, "motivo": null,
                    "hora_llegada": "2026-12-16T10:00:00-03:00", "hora_triage": "2026-12-16T10:05:00-03:00",
                    "espera_min": 60, "excedio_objetivo": false,
                    "solicitud_box": null}
                 ]}""", JsonCompareMode.STRICT));
    }

    @Test
    void ca7LaColaDeLas12CoincideConLaEntregada() throws Exception {
        JsonNode diaCompleto = EJEMPLOS.get("dia_completo");
        for (String evento : Files.readAllLines(EVENTOS)) {
            if (horaDe(evento).compareTo(diaCompleto.get("corte").asString()) <= 0) {
                enviarJson(evento);
            }
        }

        String cola = consultar("/api/v1/cola?en=2026-12-16T12:00")
                .andReturn()
                .getResponse()
                .getContentAsString();

        // Se comparan el orden, la categoría efectiva y si escaló.
        assertThat(resumen(JSON.readTree(cola).get("personas")))
                .hasSize(25)
                .isEqualTo(resumen(diaCompleto.get("cola_esperada")));
    }

    @Test
    void e5SiEmpatanVaPrimeroQuienLlegoAntes() throws Exception {
        // El triage de PAC-232 se registra primero, para que decida la llegada y no el registro.
        aceptar("EV-0073", "EV-0077", "EV-0083", "EV-0082");

        consultar("/api/v1/cola")
                .andExpect(jsonPath("$.personas[0].paciente_id").value("PAC-229"))
                .andExpect(jsonPath("$.personas[1].paciente_id").value("PAC-232"));
    }

    @Test
    void e6yE7UnEventoRechazadoNoCambiaLaCola() throws Exception {
        aceptar("EV-0001", "EV-0005");
        String antes = consultar("/api/v1/cola").andReturn().getResponse().getContentAsString();

        enviar("EV-0024")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.codigo").value("TRIAGE_SIN_LLEGADA"));
        enviar("EV-0063")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.motivo").value("PAC-201 no está en atención"));

        consultar("/api/v1/cola").andExpect(content().string(antes));
    }

    @Test
    void quienIniciaSuAtencionSaleDeLaCola() throws Exception {
        aceptar("EV-0001", "EV-0005", "EV-0034");
        consultar("/api/v1/cola").andExpect(jsonPath("$.personas").isEmpty());

        aceptar("EV-0063");
        consultar("/api/v1/cola")
                .andExpect(jsonPath("$.instante").value("2026-12-16T08:48:00-03:00"))
                .andExpect(jsonPath("$.personas").isEmpty());
    }

    @Test
    void ca4UnAltaAntesDelTriageSeRechazaYNoBloqueaALaPersona() throws Exception {
        enviar("EV-9001")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.motivo").value("PAC-240 no está en atención"))
                .andExpect(jsonPath("$.codigo").value("EGRESO_SIN_ATENCION"));

        aceptar("EV-0104", "EV-0110", "EV-0125", "EV-0130");
    }

    @Test
    void rechazaUnInstanteAnteriorAlUltimoEvento() throws Exception {
        aceptar("EV-0001");

        consultar("/api/v1/cola?en=2026-12-16T05:59")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"motivo": "el instante es anterior al último evento aceptado",
                         "codigo": "INSTANTE_ANTERIOR_AL_ULTIMO_EVENTO"}""", JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ayer", "11:05", "2026-12-16"})
    void rechazaUnInstanteInvalido(String en) throws Exception {
        consultar("/api/v1/cola?en=" + en)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("FECHA_HORA_INVALIDA"));
    }

    @Test
    void unInstanteConOtraZonaSeMuestraEnHoraDeChile() throws Exception {
        consultar("/api/v1/cola?en=2026-12-16T14:05:00Z")
                .andExpect(jsonPath("$.instante").value("2026-12-16T11:05:00-03:00"));
    }

    private void aceptar(String... eventIds) throws Exception {
        for (String eventId : eventIds) {
            enviar(eventId).andExpect(status().isCreated());
        }
    }

    private ResultActions enviar(String eventId) throws Exception {
        return enviarJson(eventoEntregado(eventId));
    }

    private ResultActions enviarJson(String evento) throws Exception {
        return mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content(evento));
    }

    private static String horaDe(String evento) {
        return JSON.readTree(evento).get("fecha_hora").asString();
    }

    private static List<String> resumen(JsonNode personas) {
        return personas.valueStream()
                .map(persona -> "%s C%d escalada=%b"
                        .formatted(
                                persona.get("paciente_id").asString(),
                                persona.get("categoria_efectiva").asInt(),
                                persona.get("escalada").asBoolean()))
                .toList();
    }

    private ResultActions consultar(String ruta) throws Exception {
        return mockMvc.perform(get(ruta));
    }

    private static String eventoEntregado(String eventId) throws IOException {
        List<String> eventos = Files.readAllLines(EVENTOS);
        return eventos.stream()
                .filter(evento -> evento.contains("\"" + eventId + "\""))
                .findFirst()
                .orElseThrow();
    }
}
