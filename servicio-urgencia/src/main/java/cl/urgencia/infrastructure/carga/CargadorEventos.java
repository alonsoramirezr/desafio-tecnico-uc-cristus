package cl.urgencia.infrastructure.carga;

import cl.urgencia.domain.model.Result;
import cl.urgencia.infrastructure.web.FechaHoraParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Envía los eventos de un archivo JSONL al servicio, uno a uno y en el orden del archivo, y muestra un resumen (plan.md,
 * A4). Con {@code --hasta}, omite los eventos posteriores a esa hora.
 *
 * <p>Uso: {@code ./gradlew cargarEventos --args="--hasta=2026-12-16T12:00"}
 */
public class CargadorEventos {

    /** La respuesta del servicio a un evento. */
    public record Respuesta(int status, String cuerpo) {}

    /** Envía un evento al servicio. Se reemplaza en las pruebas. */
    @FunctionalInterface
    public interface Envio {
        Respuesta enviar(String evento) throws IOException, InterruptedException;
    }

    private static final JsonMapper JSON = new JsonMapper();

    private final Envio envio;
    private final FechaHoraParser fechaHoraParser;

    public CargadorEventos(Envio envio, ZoneId zonaHoraria) {
        this.envio = envio;
        this.fechaHoraParser = new FechaHoraParser(zonaHoraria);
    }

    public ResumenCarga cargar(List<String> eventos, Instant hasta) throws IOException, InterruptedException {
        int aceptados = 0;
        int duplicados = 0;
        List<String> rechazados = new ArrayList<>();
        List<String> otros = new ArrayList<>();
        for (String evento : eventos) {
            if (evento.isBlank() || esPosterior(evento, hasta)) {
                continue;
            }
            Respuesta respuesta = envio.enviar(evento);
            switch (respuesta.status()) {
                case 201 -> aceptados++;
                case 200 -> duplicados++;
                case 422 -> rechazados.add(describir(respuesta));
                default -> otros.add("HTTP " + respuesta.status() + ": " + evento);
            }
        }
        return new ResumenCarga(aceptados, duplicados, rechazados, otros);
    }

    /** Un evento sin hora legible se envía igual: el servicio decide si lo rechaza. */
    private boolean esPosterior(String evento, Instant hasta) {
        if (hasta == null) {
            return false;
        }
        try {
            JsonNode fechaHora = JSON.readTree(evento).path("fecha_hora");
            return fechaHoraParser.parse(fechaHora.asString("")) instanceof Result.Success<Instant> s
                    && s.value().isAfter(hasta);
        } catch (JacksonException e) {
            return false;
        }
    }

    private static String describir(Respuesta respuesta) {
        JsonNode cuerpo = JSON.readTree(respuesta.cuerpo());
        return cuerpo.path("event_id").asString("?") + " "
                + cuerpo.path("codigo").asString("?") + ": "
                + cuerpo.path("motivo").asString("");
    }

    public static void main(String[] args) {
        switch (OpcionesCarga.desde(args)) {
            case Result.Success<OpcionesCarga> s -> System.exit(ejecutar(s.value()));
            case Result.Failure<OpcionesCarga> f -> {
                System.err.println(f.errorMessage());
                System.exit(2);
            }
        }
    }

    private static int ejecutar(OpcionesCarga opciones) {
        HttpClient cliente = HttpClient.newHttpClient();
        URI eventos = opciones.url().resolve("eventos");
        Envio envio = evento -> {
            HttpResponse<String> respuesta = cliente.send(
                    HttpRequest.newBuilder(eventos)
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(evento))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            return new Respuesta(respuesta.statusCode(), respuesta.body());
        };
        try {
            List<String> lineas = Files.readAllLines(opciones.archivo());
            ResumenCarga resumen = new CargadorEventos(envio, opciones.zona()).cargar(lineas, opciones.hasta());
            System.out.print(resumen.texto());
            return 0;
        } catch (IOException e) {
            System.err.println("No se pudo leer " + opciones.archivo() + " o conectar con " + eventos);
            return 1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return 1;
        }
    }
}
