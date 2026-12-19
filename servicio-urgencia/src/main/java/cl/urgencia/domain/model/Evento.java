package cl.urgencia.domain.model;

import java.time.Instant;
import java.util.Set;

/** Algo que ocurrió con una persona en la urgencia (FR1). */
public sealed interface Evento {

    /** Letras, números y guiones, con un máximo de 50 (FR36). */
    String FORMATO_CODIGO = "[A-Za-z0-9-]{1,50}";

    Set<String> TIPOS = Set.of("llegada", "triage", "inicio_atencion", "alta", "hospitalizacion");

    String eventId();

    String pacienteId();

    Instant fechaHora();

    record Llegada(String eventId, String pacienteId, Instant fechaHora) implements Evento {}

    record Triage(String eventId, String pacienteId, Instant fechaHora, Categoria categoria) implements Evento {}

    record InicioAtencion(String eventId, String pacienteId, Instant fechaHora, String box) implements Evento {}

    record Alta(String eventId, String pacienteId, Instant fechaHora) implements Evento {}

    record Hospitalizacion(String eventId, String pacienteId, Instant fechaHora) implements Evento {}

    static boolean esTipoConocido(String tipo) {
        return tipo != null && TIPOS.contains(tipo);
    }

    /** Crea el evento según su tipo. La categoría y el box solo se revisan en los tipos que los necesitan. */
    static Result<Evento> crear(
            String eventId, String pacienteId, String tipo, Instant fechaHora, Integer categoria, String box) {
        return switch (tipo) {
            case "llegada" -> Result.ok(new Llegada(eventId, pacienteId, fechaHora));
            case "triage" -> crearTriage(eventId, pacienteId, fechaHora, categoria);
            case "inicio_atencion" -> crearInicioAtencion(eventId, pacienteId, fechaHora, box);
            case "alta" -> Result.ok(new Alta(eventId, pacienteId, fechaHora));
            case "hospitalizacion" -> Result.ok(new Hospitalizacion(eventId, pacienteId, fechaHora));
            default -> Result.fail("el tipo de evento no existe", "TIPO_DESCONOCIDO");
        };
    }

    private static Result<Evento> crearTriage(String eventId, String pacienteId, Instant fechaHora, Integer categoria) {
        if (categoria == null || categoria < 1 || categoria > 5) {
            return Result.fail("categoria debe ser un número de 1 a 5", "CATEGORIA_INVALIDA");
        }
        return Result.ok(new Triage(eventId, pacienteId, fechaHora, Categoria.desdeNumero(categoria)));
    }

    private static Result<Evento> crearInicioAtencion(
            String eventId, String pacienteId, Instant fechaHora, String box) {
        if (box == null || !box.matches(FORMATO_CODIGO)) {
            return Result.fail("box debe tener de 1 a 50 letras, números o guiones", "BOX_INVALIDO");
        }
        return Result.ok(new InicioAtencion(eventId, pacienteId, fechaHora, box));
    }
}
