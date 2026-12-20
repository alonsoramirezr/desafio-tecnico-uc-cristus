package cl.urgencia.infrastructure.avisos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import cl.urgencia.PruebaConPostgres;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Los avisos en vivo con una conexión HTTP real (T18, FR32, G3, D44 y D45). Se leen de la base cada 100 ms y el latido
 * sale cada 300 ms, para que las pruebas no esperen.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"urgencia.avisos.cada=100ms", "urgencia.avisos.latido=300ms"})
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AvisosEnVivoTest extends PruebaConPostgres {

    private static final Duration ESPERA = Duration.ofSeconds(5);
    private static final JsonMapper JSON = new JsonMapper();

    @LocalServerPort
    private int puerto;

    @Autowired
    private MockMvc mockMvc;

    private int eventos;

    @Test
    void unaAlertaLlegaAQuienEstaConectado() throws Exception {
        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, null)) {
            assertThat(cliente.status()).isEqualTo(200);
            assertThat(cliente.confirmoLaConexion()).isTrue();

            excederObjetivo("PAC-1", "09:00", "10:01");

            Map<String, String> aviso = cliente.siguienteAviso(ESPERA);
            assertThat(aviso).containsEntry("id", "1").containsEntry("event", "aviso");
            assertThat(JSON.readTree(aviso.get("data"))).isEqualTo(JSON.readTree("""
                            {"tipo": "TIEMPO_EXCEDIDO", "hora": "2026-12-16T10:01:00-03:00",
                             "detalle": "PAC-1 espera 61 min > objetivo 60 min de C3", "paciente_ids": ["PAC-1"]}"""));
        }
    }

    @Test
    void alReconectarConElUltimoRecibidoLlegaLoQueSePerdio() throws Exception {
        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, null)) {
            excederObjetivo("PAC-1", "09:00", "10:01");
            assertThat(cliente.siguienteAviso(ESPERA)).containsEntry("id", "1");
        }

        excederObjetivo("PAC-2", "10:30", "11:31"); // nadie conectado

        try (ClienteEnVivo reconectado = new ClienteEnVivo(puerto, "1")) {
            Map<String, String> perdido = reconectado.siguienteAviso(ESPERA);
            assertThat(perdido).containsEntry("id", "2");
            assertThat(datos(perdido).get("paciente_ids").get(0).asString()).isEqualTo("PAC-2");
            assertThat(reconectado.siguienteAviso(Duration.ofMillis(500))).isEmpty();
        }
    }

    @Test
    void laPrimeraConexionSoloRecibeLosAvisosNuevos() throws Exception {
        excederObjetivo("PAC-1", "09:00", "10:01");

        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, null)) {
            excederObjetivo("PAC-2", "10:30", "11:31");

            Map<String, String> aviso = cliente.siguienteAviso(ESPERA);
            assertThat(aviso).containsEntry("id", "2");
            assertThat(datos(aviso).get("paciente_ids").get(0).asString()).isEqualTo("PAC-2");
        }
    }

    @Test
    void laConexionRecibeUnLatidoAunqueNoHayaAvisos() throws Exception {
        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, null)) {
            assertThat(cliente.recibeLatido(ESPERA)).isTrue();
        }
    }

    /** Cerrar la conexión es normal: se quita de las abiertas sin anotarlo como error interno. */
    @Test
    void cerrarLaConexionNoEsUnErrorInterno(CapturedOutput salida) throws Exception {
        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, null)) {
            assertThat(cliente.recibeLatido(ESPERA)).isTrue();
        }
        Thread.sleep(1500); // varios latidos: el servicio nota que la conexión se cerró

        assertThat(salida.getAll()).doesNotContain("ERROR_INTERNO");
    }

    @Test
    void unUltimoRecibidoQueNoEsNumeroSeRechaza() throws Exception {
        try (ClienteEnVivo cliente = new ClienteEnVivo(puerto, "abc")) {
            assertThat(cliente.status()).isEqualTo(400);
            assertThat(JSON.readTree(cliente.cuerpo()).get("codigo").asString()).isEqualTo("LAST_EVENT_ID_INVALIDO");
        }
    }

    /** La persona llega y se clasifica C3; otra llega después, y con ella se detecta que excedió los 60 minutos. */
    private void excederObjetivo(String pacienteId, String hora, String horaDeteccion) throws Exception {
        enviar(pacienteId, "llegada", hora, null);
        enviar(pacienteId, "triage", hora, 3);
        enviar("PAC-X" + eventos, "llegada", horaDeteccion, null);
    }

    private void enviar(String pacienteId, String tipo, String hora, Integer categoria) throws Exception {
        String categoriaJson = categoria == null ? "" : ", \"categoria\": " + categoria;
        mockMvc.perform(
                post("/api/v1/eventos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"event_id": "EV-%d", "paciente_id": "%s", "tipo": "%s", "fecha_hora": "2026-12-16T%s"%s}""".formatted(
                                ++eventos, pacienteId, tipo, hora, categoriaJson)));
    }

    private static JsonNode datos(Map<String, String> aviso) {
        return JSON.readTree(aviso.get("data"));
    }
}
