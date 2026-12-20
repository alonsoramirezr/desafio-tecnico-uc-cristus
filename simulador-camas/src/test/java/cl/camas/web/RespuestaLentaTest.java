package cl.camas.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Con el simulador real por HTTP: una respuesta lenta deja el box asignado aunque el cliente ya no espere (D22 y T21).
 * La secuencia fija es lenta y luego éxito; en modo rápido, la demora máxima de 6 s queda en 600 ms.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "camas.secuencia=LENTA,EXITO",
            "camas.rapido=true",
            "camas.archivo=${java.io.tmpdir}/camas-${random.uuid}.json"
        })
class RespuestaLentaTest {

    private static final HttpClient CLIENTE = HttpClient.newHttpClient();

    @LocalServerPort
    private int puerto;

    @Test
    void elClienteDejaDeEsperarPeroElBoxQuedaAsignadoYLaMismaClaveLoRecupera() throws Exception {
        HttpRequest asignar = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + "/asignar"))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofMillis(200))
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"paciente_id": "PAC-1", "clave": "clave-1"}"""))
                .build();

        assertThatThrownBy(() -> CLIENTE.send(asignar, HttpResponse.BodyHandlers.ofString()))
                .isInstanceOf(HttpTimeoutException.class);
        assertThat(get("/estado")).contains("\"paciente_id\":\"PAC-1\"", "\"box\":\"BOX-1\"");

        HttpResponse<String> reintento = CLIENTE.send(
                HttpRequest.newBuilder(asignar.uri())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("""
                                {"paciente_id": "PAC-1", "clave": "clave-1"}"""))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(reintento.statusCode()).isEqualTo(200);
        assertThat(reintento.body()).contains("\"box\":\"BOX-1\"");
        assertThat(get("/estado")).contains("\"libres\":7");
    }

    private String get(String ruta) throws Exception {
        return CLIENTE.send(
                        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + puerto + ruta))
                                .build(),
                        HttpResponse.BodyHandlers.ofString())
                .body();
    }
}
