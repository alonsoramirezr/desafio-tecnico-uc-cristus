package cl.urgencia.infrastructure.camas;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

/** Un camas mínimo con el servidor HTTP del JDK: cada ruta responde lo que la prueba indique (D61). */
public class CamasDePrueba implements AutoCloseable {

    public record Respuesta(int status, String cuerpo, Duration demora) {}

    private final HttpServer server;
    private final Map<String, Respuesta> respuestas = new ConcurrentHashMap<>();
    private final List<String> recibidos = new CopyOnWriteArrayList<>();

    public CamasDePrueba() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", intercambio -> {
            String ruta = intercambio.getRequestURI().getPath();
            recibidos.add(ruta + " " + new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            Respuesta respuesta = respuestas.getOrDefault(ruta, new Respuesta(404, "", Duration.ZERO));
            try {
                Thread.sleep(respuesta.demora());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] cuerpo = respuesta.cuerpo().getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(respuesta.status(), cuerpo.length == 0 ? -1 : cuerpo.length);
            try (OutputStream salida = intercambio.getResponseBody()) {
                salida.write(cuerpo);
            } catch (IOException e) {
                // el cliente ya no espera la respuesta
            }
        });
        server.start();
    }

    public void responder(String ruta, int status, String cuerpo) {
        responder(ruta, status, cuerpo, Duration.ZERO);
    }

    public void responder(String ruta, int status, String cuerpo, Duration demora) {
        respuestas.put(ruta, new Respuesta(status, cuerpo, demora));
    }

    /** Olvida las respuestas indicadas y lo recibido, para la prueba siguiente. */
    public void reiniciar() {
        respuestas.clear();
        recibidos.clear();
    }

    public List<String> recibidos() {
        return List.copyOf(recibidos);
    }

    public URI url() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
