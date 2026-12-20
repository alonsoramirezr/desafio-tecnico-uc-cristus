package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cl.urgencia.PruebaConPostgres;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Los archivos entregados de principio a fin, contra los resultados esperados (CA7 y CA8). */
@SpringBootTest
@AutoConfigureMockMvc
class DiaCompletoTest extends PruebaConPostgres {

    private static final Path EVENTOS = Path.of("../05_urgencia/eventos.jsonl");
    private static final JsonMapper JSON = new JsonMapper();
    private static final JsonNode DIA_COMPLETO = JSON.readTree(
                    Path.of("../05_urgencia/ejemplos_aceptacion.json").toFile())
            .get("dia_completo");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void ca7HastaLas12CoincidenEventosDuplicadosYRechazos() throws Exception {
        Resumen resumen = enviarHasta(DIA_COMPLETO.get("corte").asString());

        assertThat(resumen.enviados())
                .isEqualTo(DIA_COMPLETO.get("eventos_hasta_el_corte").asInt());
        assertThat(resumen.porCodigo().get(200))
                .isEqualTo(DIA_COMPLETO.get("duplicados_ignorados").asInt());
        assertThat(resumen.rechazados())
                .containsExactlyElementsOf(DIA_COMPLETO
                        .get("rechazados")
                        .valueStream()
                        .map(JsonNode::asString)
                        .toList());
        assertThat(resumen.porCodigo()).isEqualTo(Map.of(201, 152, 200, 5, 422, 4));

        JsonNode cola = consultar("/api/v1/cola?en=2026-12-16T12:00");
        assertThat(cola.get("personas").size())
                .isEqualTo(DIA_COMPLETO.get("cola_esperada").size());
    }

    @Test
    void ca8ElDiaCompletoEmiteLasOnceAlertasEntregadas() throws Exception {
        Resumen resumen = enviarHasta("2026-12-16T23:59");

        assertThat(resumen.porCodigo()).isEqualTo(Map.of(201, 298, 200, 9, 422, 4));
        List<String> horas = consultar("/api/v1/alertas?tipo=SATURACION")
                .get("alertas")
                .valueStream()
                .map(alerta -> alerta.get("hora").asString().substring(0, 16))
                .toList();
        assertThat(horas)
                .isEqualTo(DIA_COMPLETO
                        .get("alertas_saturacion_a_lo_largo_del_dia")
                        .valueStream()
                        .map(JsonNode::asString)
                        .toList());
    }

    @Test
    void elDiaCompletoAvisaElTiempoExcedidoYElEscalamientoUnaVezPorPersona() throws Exception {
        enviarHasta("2026-12-16T23:59");

        List<String> excedidos = consultar("/api/v1/alertas?tipo=TIEMPO_EXCEDIDO")
                .get("alertas")
                .valueStream()
                .map(alerta -> alerta.get("paciente_ids").get(0).asString())
                .toList();
        assertThat(excedidos).isNotEmpty().doesNotHaveDuplicates();
        // Con el reloj de eventos se detecta con el primer evento después de las 11:00, que llega a las 11:08.
        assertThat(jdbcTemplate.queryForList(
                        "select detalle from historial where paciente_id = 'PAC-104' and tipo = 'ESCALAMIENTO'",
                        String.class))
                .containsExactly("escalada de C4 a C3: espera 248 min > 2 x 120 min");
    }

    /** Envía, en el orden del archivo, los eventos con hora hasta el corte indicado. */
    private Resumen enviarHasta(String corte) throws Exception {
        Map<Integer, Integer> porCodigo = new TreeMap<>();
        List<String> rechazados = new ArrayList<>();
        int enviados = 0;
        for (String evento : Files.readAllLines(EVENTOS)) {
            JsonNode json = JSON.readTree(evento);
            if (json.get("fecha_hora").asString().compareTo(corte) > 0) {
                continue;
            }
            MockHttpServletResponse respuesta = mockMvc.perform(post("/api/v1/eventos")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(evento))
                    .andReturn()
                    .getResponse();
            enviados++;
            porCodigo.merge(respuesta.getStatus(), 1, Integer::sum);
            if (respuesta.getStatus() == 422) {
                rechazados.add(json.get("event_id").asString());
            }
        }
        return new Resumen(enviados, porCodigo, rechazados);
    }

    private JsonNode consultar(String ruta) throws Exception {
        return JSON.readTree(
                mockMvc.perform(get(ruta)).andReturn().getResponse().getContentAsString());
    }

    private record Resumen(int enviados, Map<Integer, Integer> porCodigo, List<String> rechazados) {}
}
