package cl.urgencia.domain.model;

import java.time.Instant;

/**
 * La solicitud de box de una persona, con una sola clave para todos sus intentos (FR15). No cambia: cada paso crea una
 * nueva.
 *
 * <p>{@code box} es el que asignó camas, o {@code null}. {@code motivo} solo está si quedó pendiente. {@code liberacion}
 * es {@code null} mientras no haya nada que liberar. {@code reservadaHasta} marca que un procesador la está atendiendo;
 * si vence, otro la retoma con la misma clave (D13). {@code alertada} evita repetir la alerta de pendiente (D25).
 */
public record SolicitudBox(
        String pacienteId,
        String clave,
        SituacionSolicitud situacion,
        String box,
        MotivoPendiente motivo,
        Liberacion liberacion,
        Instant reservadaHasta,
        boolean alertada,
        Instant creada) {

    public static SolicitudBox nueva(String pacienteId, String clave, Instant creada) {
        return new SolicitudBox(
                pacienteId, clave, SituacionSolicitud.SOLICITADA, null, null, null, null, false, creada);
    }

    public boolean reservadaEn(Instant instante) {
        return reservadaHasta != null && reservadaHasta.isAfter(instante);
    }

    /** Puede recibir box: nueva, pendiente, o en curso con la reserva vencida porque el servicio se reinició. */
    public boolean esperaBox(Instant instante) {
        return situacion == SituacionSolicitud.SOLICITADA
                || situacion == SituacionSolicitud.PENDIENTE
                || (situacion == SituacionSolicitud.EN_CURSO && !reservadaEn(instante));
    }

    /** Todavía no se ha intentado en esta pasada: adelanta la pasada aunque la pausa no haya vencido (D56). */
    public boolean esNueva(Instant instante) {
        return situacion == SituacionSolicitud.SOLICITADA
                || (situacion == SituacionSolicitud.EN_CURSO && !reservadaEn(instante));
    }

    public SolicitudBox reservar(Instant hasta) {
        return new SolicitudBox(
                pacienteId, clave, SituacionSolicitud.EN_CURSO, box, motivo, liberacion, hasta, alertada, creada);
    }

    /** Reserva la solicitud para una operación de liberación, sin cambiar su situación. */
    public SolicitudBox reservarLiberacion(Instant hasta) {
        return new SolicitudBox(pacienteId, clave, situacion, box, motivo, liberacion, hasta, alertada, creada);
    }

    public SolicitudBox asignar(String nuevoBox) {
        return new SolicitudBox(
                pacienteId, clave, SituacionSolicitud.ASIGNADA, nuevoBox, null, liberacion, null, alertada, creada);
    }

    public SolicitudBox dejarPendiente(MotivoPendiente nuevoMotivo) {
        return new SolicitudBox(
                pacienteId, clave, SituacionSolicitud.PENDIENTE, box, nuevoMotivo, liberacion, null, alertada, creada);
    }

    public SolicitudBox alertar() {
        return new SolicitudBox(pacienteId, clave, situacion, box, motivo, liberacion, reservadaHasta, true, creada);
    }

    /** Conserva la reserva: si hay una llamada en curso, termina antes de decidir qué liberar (D60). */
    public SolicitudBox cancelar() {
        return new SolicitudBox(
                pacienteId,
                clave,
                SituacionSolicitud.CANCELADA,
                box,
                motivo,
                liberacion,
                reservadaHasta,
                alertada,
                creada);
    }

    /** La llamada en curso o una anterior pudo dejar un box en camas: hay que consultarlo antes de liberar (D60). */
    public SolicitudBox cancelarYVerificar() {
        return new SolicitudBox(
                pacienteId,
                clave,
                SituacionSolicitud.CANCELADA,
                box,
                motivo,
                Liberacion.VERIFICAR,
                reservadaHasta,
                alertada,
                creada);
    }

    public SolicitudBox conBox(String nuevoBox) {
        return new SolicitudBox(
                pacienteId, clave, situacion, nuevoBox, motivo, liberacion, reservadaHasta, alertada, creada);
    }

    public SolicitudBox conLiberacion(Liberacion nuevaLiberacion) {
        return new SolicitudBox(pacienteId, clave, situacion, box, motivo, nuevaLiberacion, null, alertada, creada);
    }

    public SolicitudBox sinReserva() {
        return new SolicitudBox(pacienteId, clave, situacion, box, motivo, liberacion, null, alertada, creada);
    }
}
