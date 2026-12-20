package cl.urgencia.infrastructure.carga;

import cl.urgencia.domain.model.Result;
import cl.urgencia.infrastructure.web.FechaHoraParser;
import java.net.URI;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;

/** Lo que recibe el comando de carga. Sin {@code --hasta}, se envía el archivo completo. */
public record OpcionesCarga(Path archivo, URI url, ZoneId zona, Instant hasta) {

    static final String ARCHIVO = "05_urgencia/eventos.jsonl";
    static final String URL = "http://localhost:8080/api/v1";
    static final String ZONA = "America/Santiago";

    public static Result<OpcionesCarga> desde(String... args) {
        String archivo = ARCHIVO;
        String url = URL;
        String zona = ZONA;
        String hasta = null;
        for (String arg : args) {
            String[] partes = arg.split("=", 2);
            if (partes.length != 2) {
                return invalida(arg);
            }
            switch (partes[0]) {
                case "--archivo" -> archivo = partes[1];
                case "--url" -> url = partes[1];
                case "--zona" -> zona = partes[1];
                case "--hasta" -> hasta = partes[1];
                default -> {
                    return invalida(arg);
                }
            }
        }
        return conHasta(Path.of(archivo), url, zona, hasta);
    }

    private static Result<OpcionesCarga> conHasta(Path archivo, String url, String zona, String hasta) {
        try {
            URI uri = URI.create(url.endsWith("/") ? url : url + "/");
            ZoneId zonaHoraria = ZoneId.of(zona);
            if (hasta == null) {
                return Result.ok(new OpcionesCarga(archivo, uri, zonaHoraria, null));
            }
            return switch (new FechaHoraParser(zonaHoraria).parse(hasta)) {
                case Result.Success<Instant> s -> Result.ok(new OpcionesCarga(archivo, uri, zonaHoraria, s.value()));
                case Result.Failure<Instant> f -> Result.fail("--hasta: " + f.errorMessage(), f.errorCode());
            };
        } catch (IllegalArgumentException | DateTimeException e) {
            return Result.fail("--url o --zona no son válidas", "OPCION_INVALIDA");
        }
    }

    private static Result<OpcionesCarga> invalida(String arg) {
        return Result.fail(
                "opción desconocida: " + arg
                        + ". Se aceptan --hasta, --archivo, --url y --zona, con la forma --opcion=valor",
                "OPCION_INVALIDA");
    }
}
