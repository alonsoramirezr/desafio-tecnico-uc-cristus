package cl.urgencia.infrastructure.camas;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.RespuestaCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.ports.out.EstadoDeCamas;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** El conector distingue box, 503, demora, sin conexión y sin boxes (T23, FR14 y FR31). */
class CamasHttpTest {

    private static final Duration TIEMPO_MAXIMO = Duration.ofMillis(500);

    private final CamasDePrueba camas = new CamasDePrueba();
    private final CamasHttp conector = new CamasHttp(new JsonMapper(), camas.url(), TIEMPO_MAXIMO);

    CamasHttpTest() throws IOException {}

    @AfterEach
    void detener() {
        camas.close();
    }

    @Test
    void unBoxAsignado() {
        camas.responder("/asignar", 200, "{\"paciente_id\":\"PAC-1\",\"box\":\"BOX-3\"}");

        assertThat(conector.asignar("PAC-1", "box-1")).isEqualTo(new RespuestaCamas(ResultadoCamas.ASIGNADO, "BOX-3"));
        assertThat(camas.recibidos()).containsExactly("/asignar {\"paciente_id\":\"PAC-1\",\"clave\":\"box-1\"}");
    }

    @Test
    void un503EsFalla() {
        camas.responder("/asignar", 503, "{\"motivo\":\"no disponible\",\"codigo\":\"CAMAS_NO_DISPONIBLE\"}");

        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.FALLA);
    }

    @Test
    void masDelTiempoMaximoEsDemora() {
        camas.responder("/asignar", 200, "{\"box\":\"BOX-1\"}", Duration.ofSeconds(2));

        long inicio = System.nanoTime();
        RespuestaCamas respuesta = conector.asignar("PAC-1", "box-1");

        assertThat(respuesta.resultado()).isEqualTo(ResultadoCamas.DEMORA);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(1500));
    }

    @Test
    void sinServidorEsSinConexion() throws IOException {
        int puertoLibre;
        try (ServerSocket socket = new ServerSocket(0)) {
            puertoLibre = socket.getLocalPort();
        }
        CamasHttp sinCamas =
                new CamasHttp(new JsonMapper(), URI.create("http://127.0.0.1:" + puertoLibre), TIEMPO_MAXIMO);

        assertThat(sinCamas.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.SIN_CONEXION);
        assertThat(sinCamas.consultarEstado().resultado()).isEqualTo(ResultadoCamas.SIN_CONEXION);
    }

    @Test
    void sinBoxesYClaveLiberadaSeDistinguenPorElCodigo() {
        camas.responder("/asignar", 409, "{\"motivo\":\"no quedan\",\"codigo\":\"SIN_BOXES\"}");
        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.SIN_BOXES);

        camas.responder("/asignar", 409, "{\"motivo\":\"liberada\",\"codigo\":\"CLAVE_LIBERADA\"}");
        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.CLAVE_LIBERADA);
    }

    @Test
    void loDemasEsInesperado() {
        camas.responder("/asignar", 422, "{\"codigo\":\"CLAVE_DE_OTRA_PERSONA\"}");
        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.INESPERADA);

        camas.responder("/asignar", 200, "no es json");
        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.INESPERADA);

        camas.responder("/asignar", 200, "{\"box\":null}");
        assertThat(conector.asignar("PAC-1", "box-1").resultado()).isEqualTo(ResultadoCamas.INESPERADA);
    }

    @Test
    void liberarDevuelveElBoxOSinBoxSiLaClaveNoTeniaUno() {
        camas.responder("/liberar", 200, "{\"clave\":\"box-1\",\"box\":\"BOX-2\"}");
        assertThat(conector.liberar("box-1")).isEqualTo(new RespuestaCamas(ResultadoCamas.LIBERADO, "BOX-2"));

        camas.responder("/liberar", 200, "{\"clave\":\"box-1\",\"box\":null}");
        assertThat(conector.liberar("box-1")).isEqualTo(new RespuestaCamas(ResultadoCamas.LIBERADO, null));

        camas.responder("/liberar", 503, "{}");
        assertThat(conector.liberar("box-1").resultado()).isEqualTo(ResultadoCamas.FALLA);
    }

    @Test
    void elEstadoDaElBoxDeCadaClave() {
        camas.responder("/estado", 200, """
                {"asignaciones":[{"paciente_id":"PAC-1","box":"BOX-1","clave":"box-1"},
                                 {"paciente_id":"PAC-2","box":"BOX-2","clave":"box-2"}],"libres":6}""");

        assertThat(conector.consultarEstado())
                .isEqualTo(new EstadoDeCamas(ResultadoCamas.CONSULTADO, Map.of("box-1", "BOX-1", "box-2", "BOX-2")));
    }
}
