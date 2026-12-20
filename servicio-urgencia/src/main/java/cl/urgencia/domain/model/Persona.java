package cl.urgencia.domain.model;

import java.time.Instant;

/**
 * Una persona en la urgencia. No cambia: cada transición crea una nueva (tabla de estados, FR4).
 *
 * <p>La categoría, la hora y el orden del triage son {@code null} hasta que lo recibe. {@code ultimaHora} es la de su
 * último evento aceptado. {@code box} es el de su atención, o {@code null} si no ha comenzado.
 */
public record Persona(
        String pacienteId,
        Estado estado,
        Instant horaLlegada,
        Categoria categoria,
        Instant horaTriage,
        Long ordenTriage,
        Instant ultimaHora,
        String box) {

    /** Una persona que todavía no inicia su atención. */
    public Persona(
            String pacienteId,
            Estado estado,
            Instant horaLlegada,
            Categoria categoria,
            Instant horaTriage,
            Long ordenTriage,
            Instant ultimaHora) {
        this(pacienteId, estado, horaLlegada, categoria, horaTriage, ordenTriage, ultimaHora, null);
    }

    public static Persona registrarLlegada(Evento.Llegada llegada) {
        Instant hora = llegada.fechaHora();
        return new Persona(llegada.pacienteId(), Estado.LLEGO, hora, null, null, null, hora);
    }

    public Result<Persona> registrarTriage(Evento.Triage triage, long orden) {
        Persona conTriage =
                new Persona(pacienteId, estado, horaLlegada, triage.categoria(), triage.fechaHora(), orden, ultimaHora);
        return switch (estado) {
            case LLEGO -> conTriage.pasarA(Estado.EN_ESPERA, triage.fechaHora());
            case EN_ESPERA, EN_ATENCION, EGRESADA ->
                Result.fail(pacienteId + " ya tiene un triage registrado", "TRIAGE_REPETIDO");
        };
    }

    public Result<Persona> iniciarAtencion(Evento.InicioAtencion inicio) {
        return switch (estado) {
            case EN_ESPERA -> conBox(inicio.box()).pasarA(Estado.EN_ATENCION, inicio.fechaHora());
            case LLEGO -> inicioSinTriage(pacienteId);
            case EN_ATENCION, EGRESADA -> Result.fail(pacienteId + " ya inició su atención", "INICIO_REPETIDO");
        };
    }

    /** Termina la atención, por alta o por hospitalización. */
    public Result<Persona> egresar(Instant fechaHora) {
        return switch (estado) {
            case EN_ATENCION -> pasarA(Estado.EGRESADA, fechaHora);
            case LLEGO, EN_ESPERA -> egresoSinAtencion(pacienteId);
            case EGRESADA -> Result.fail(pacienteId + " ya egresó", "EGRESO_REPETIDO");
        };
    }

    public static Result<Persona> inicioSinTriage(String pacienteId) {
        return Result.fail(pacienteId + " no tiene un triage registrado", "INICIO_SIN_TRIAGE");
    }

    public static Result<Persona> egresoSinAtencion(String pacienteId) {
        return Result.fail(pacienteId + " no está en atención", "EGRESO_SIN_ATENCION");
    }

    private Persona conBox(String nuevoBox) {
        return new Persona(pacienteId, estado, horaLlegada, categoria, horaTriage, ordenTriage, ultimaHora, nuevoBox);
    }

    private Result<Persona> pasarA(Estado nuevoEstado, Instant fechaHora) {
        if (fechaHora.isBefore(ultimaHora)) {
            return Result.fail("la hora es anterior al último evento de " + pacienteId, "HORA_ANTERIOR");
        }
        return Result.ok(
                new Persona(pacienteId, nuevoEstado, horaLlegada, categoria, horaTriage, ordenTriage, fechaHora, box));
    }
}
