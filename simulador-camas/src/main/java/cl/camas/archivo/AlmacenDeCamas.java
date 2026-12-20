package cl.camas.archivo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import tools.jackson.databind.json.JsonMapper;

/**
 * Guarda el estado completo en un archivo JSON. Escribe primero un temporal y lo pone en el lugar del archivo de una vez,
 * así un corte a mitad de la escritura nunca deja un archivo incompleto (D53).
 */
public class AlmacenDeCamas {

    private static final JsonMapper JSON = new JsonMapper();

    private final Path archivo;

    public AlmacenDeCamas(Path archivo) {
        this.archivo = archivo;
    }

    public EstadoGuardado cargar() {
        if (!Files.exists(archivo)) {
            return EstadoGuardado.vacio();
        }
        return JSON.readValue(archivo.toFile(), EstadoGuardado.class);
    }

    public void guardar(EstadoGuardado estado) {
        try {
            Path carpeta = archivo.toAbsolutePath().getParent();
            Files.createDirectories(carpeta);
            Path temporal = Files.createTempFile(carpeta, "camas", ".tmp");
            JSON.writeValue(temporal.toFile(), estado);
            Files.move(temporal, archivo, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("no se pudo guardar el estado del simulador", e);
        }
    }
}
