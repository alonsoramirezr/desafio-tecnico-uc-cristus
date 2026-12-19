package cl.urgencia.dominio;

import java.time.Instant;

/** Algo que ocurrió con una persona en la urgencia (FR1). */
public sealed interface Evento {

    String eventId();

    String pacienteId();

    Instant fechaHora();

    record Llegada(String eventId, String pacienteId, Instant fechaHora) implements Evento {}

    record Triage(String eventId, String pacienteId, Instant fechaHora, Categoria categoria) implements Evento {}

    record InicioAtencion(String eventId, String pacienteId, Instant fechaHora, String box) implements Evento {}

    record Alta(String eventId, String pacienteId, Instant fechaHora) implements Evento {}

    record Hospitalizacion(String eventId, String pacienteId, Instant fechaHora) implements Evento {}
}
