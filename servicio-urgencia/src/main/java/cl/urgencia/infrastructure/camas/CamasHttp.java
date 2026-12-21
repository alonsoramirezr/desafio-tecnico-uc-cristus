package cl.urgencia.infrastructure.camas;

import cl.urgencia.domain.model.RespuestaCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.ports.out.CamasPort;
import cl.urgencia.domain.ports.out.EstadoDeCamas;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Llama a camas por HTTP y distingue box, 503, demora, sin conexión y sin boxes (T23, FR14 y FR31). Nunca lanza: todo
 * problema se devuelve como resultado, para que el procesador decida si reintentar.
 */
public class CamasHttp implements CamasPort {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final URI url;
    private final Duration tiempoMaximo;

    public CamasHttp(ObjectMapper objectMapper, URI url, Duration tiempoMaximo) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(tiempoMaximo).build();
        this.objectMapper = objectMapper;
        this.url = url;
        this.tiempoMaximo = tiempoMaximo;
    }

    @Override
    public RespuestaCamas asignar(String pacienteId, String clave) {
        Llamada llamada = post("/asignar", new AsignarCuerpo(pacienteId, clave));
        if (llamada.resultado() != null) {
            return RespuestaCamas.de(llamada.resultado());
        }
        return switch (llamada.status()) {
            case 200 -> leerBox(llamada.cuerpo(), ResultadoCamas.ASIGNADO);
            case 503 -> RespuestaCamas.de(ResultadoCamas.FALLA);
            case 409 -> RespuestaCamas.de(conflicto(llamada.cuerpo()));
            default -> RespuestaCamas.de(ResultadoCamas.INESPERADA);
        };
    }

    @Override
    public RespuestaCamas liberar(String clave) {
        Llamada llamada = post("/liberar", new LiberarCuerpo(clave));
        if (llamada.resultado() != null) {
            return RespuestaCamas.de(llamada.resultado());
        }
        return switch (llamada.status()) {
            case 200 -> leerBox(llamada.cuerpo(), ResultadoCamas.LIBERADO);
            case 503 -> RespuestaCamas.de(ResultadoCamas.FALLA);
            default -> RespuestaCamas.de(ResultadoCamas.INESPERADA);
        };
    }

    @Override
    public EstadoDeCamas consultarEstado() {
        Llamada llamada = enviar(HttpRequest.newBuilder(url.resolve("/estado")).GET());
        if (llamada.resultado() != null) {
            return new EstadoDeCamas(llamada.resultado(), Map.of());
        }
        if (llamada.status() == 503) {
            return new EstadoDeCamas(ResultadoCamas.FALLA, Map.of());
        }
        if (llamada.status() != 200) {
            return new EstadoDeCamas(ResultadoCamas.INESPERADA, Map.of());
        }
        try {
            Map<String, String> boxes = new HashMap<>();
            for (JsonNode asignacion : objectMapper.readTree(llamada.cuerpo()).required("asignaciones")) {
                boxes.put(
                        asignacion.required("clave").asString(),
                        asignacion.required("box").asString());
            }
            return new EstadoDeCamas(ResultadoCamas.CONSULTADO, boxes);
        } catch (JacksonException e) {
            return new EstadoDeCamas(ResultadoCamas.INESPERADA, Map.of());
        }
    }

    /** El cuerpo de un 409 dice si faltan boxes o si la clave ya se anuló. */
    private ResultadoCamas conflicto(String cuerpo) {
        try {
            String codigo = objectMapper.readTree(cuerpo).path("codigo").asString("");
            return switch (codigo) {
                case "SIN_BOXES" -> ResultadoCamas.SIN_BOXES;
                case "CLAVE_LIBERADA" -> ResultadoCamas.CLAVE_LIBERADA;
                default -> ResultadoCamas.INESPERADA;
            };
        } catch (JacksonException e) {
            return ResultadoCamas.INESPERADA;
        }
    }

    /** Asignar exige un box; liberar acepta {@code null}, porque la clave pudo no tener uno (D50). */
    private RespuestaCamas leerBox(String cuerpo, ResultadoCamas resultado) {
        try {
            JsonNode box = objectMapper.readTree(cuerpo).path("box");
            if (box.isString()) {
                return new RespuestaCamas(resultado, box.asString());
            }
            if (resultado == ResultadoCamas.LIBERADO && (box.isNull() || box.isMissingNode())) {
                return new RespuestaCamas(resultado, null);
            }
            return RespuestaCamas.de(ResultadoCamas.INESPERADA);
        } catch (JacksonException e) {
            return RespuestaCamas.de(ResultadoCamas.INESPERADA);
        }
    }

    private Llamada post(String ruta, Object cuerpo) {
        String json = objectMapper.writeValueAsString(cuerpo);
        return enviar(HttpRequest.newBuilder(url.resolve(ruta))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)));
    }

    private Llamada enviar(HttpRequest.Builder peticion) {
        try {
            HttpResponse<String> respuesta =
                    httpClient.send(peticion.timeout(tiempoMaximo).build(), HttpResponse.BodyHandlers.ofString());
            return new Llamada(null, respuesta.statusCode(), respuesta.body());
        } catch (HttpConnectTimeoutException e) {
            return new Llamada(ResultadoCamas.SIN_CONEXION, 0, null);
        } catch (HttpTimeoutException e) {
            return new Llamada(ResultadoCamas.DEMORA, 0, null);
        } catch (IOException e) {
            return new Llamada(ResultadoCamas.SIN_CONEXION, 0, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Llamada(ResultadoCamas.SIN_CONEXION, 0, null);
        }
    }

    private record AsignarCuerpo(
            @JsonProperty("paciente_id") String pacienteId,
            @JsonProperty("clave") String clave) {}

    private record LiberarCuerpo(@JsonProperty("clave") String clave) {}

    /** {@code resultado} solo está si no hubo respuesta HTTP. */
    private record Llamada(ResultadoCamas resultado, int status, String cuerpo) {}
}
