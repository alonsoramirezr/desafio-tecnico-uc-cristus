package cl.urgencia.infrastructure.avisos;

import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/** Una conexión real a los avisos en vivo, como la abriría un navegador. Lee las líneas en otro hilo. */
final class ClienteEnVivo implements AutoCloseable {

    private static final HttpClient CLIENTE = HttpClient.newHttpClient();
    private static final Duration ESPERA_CONEXION = Duration.ofSeconds(2);

    private final HttpResponse<Stream<String>> respuesta;
    private final BlockingQueue<String> lineas = new LinkedBlockingQueue<>();

    ClienteEnVivo(int puerto, String ultimoRecibido) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + puerto + "/api/v1/avisos/en-vivo"))
                .header("Accept", "text/event-stream")
                .timeout(ESPERA_CONEXION);
        if (ultimoRecibido != null) {
            peticion.header("Last-Event-ID", ultimoRecibido);
        }
        respuesta = CLIENTE.send(peticion.build(), HttpResponse.BodyHandlers.ofLines());
        Thread.ofVirtual().start(this::leer);
    }

    /** Si llegó el comentario que confirma la conexión. */
    boolean confirmoLaConexion() throws InterruptedException {
        String linea = lineas.poll(1, TimeUnit.SECONDS);
        return linea != null && linea.startsWith(":") && linea.contains("conectado");
    }

    int status() {
        return respuesta.statusCode();
    }

    /** Los campos del siguiente aviso (id, event, data), sin los latidos. Vacío si no llega a tiempo. */
    Map<String, String> siguienteAviso(Duration espera) throws InterruptedException {
        Instant limite = Instant.now().plus(espera);
        Map<String, String> campos = new LinkedHashMap<>();
        while (Instant.now().isBefore(limite)) {
            String linea = lineas.poll(Duration.between(Instant.now(), limite).toMillis(), TimeUnit.MILLISECONDS);
            if (linea == null) {
                break;
            }
            if (linea.isEmpty() && !campos.isEmpty()) {
                return campos;
            }
            int separador = linea.indexOf(':');
            if (separador > 0) {
                campos.put(linea.substring(0, separador), linea.substring(separador + 1));
            }
        }
        return Map.of();
    }

    /** Espera una línea de comentario con el latido. */
    boolean recibeLatido(Duration espera) throws InterruptedException {
        Instant limite = Instant.now().plus(espera);
        while (Instant.now().isBefore(limite)) {
            String linea = lineas.poll(Duration.between(Instant.now(), limite).toMillis(), TimeUnit.MILLISECONDS);
            if (linea != null && linea.startsWith(":") && linea.contains("latido")) {
                return true;
            }
        }
        return false;
    }

    String cuerpo() throws InterruptedException {
        StringBuilder cuerpo = new StringBuilder();
        String linea;
        while ((linea = lineas.poll(1, TimeUnit.SECONDS)) != null) {
            cuerpo.append(linea);
        }
        return cuerpo.toString();
    }

    @Override
    public void close() {
        respuesta.body().close();
    }

    private void leer() {
        try {
            respuesta.body().forEach(lineas::add);
        } catch (UncheckedIOException e) {
            // La conexión se cerró.
        }
    }
}
