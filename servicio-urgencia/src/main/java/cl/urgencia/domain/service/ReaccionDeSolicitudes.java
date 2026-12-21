package cl.urgencia.domain.service;

import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Liberacion;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Lo que un evento cambia en la solicitud de box (FR20, FR30, D41 y D60). Solo deja anotado qué hacer: las llamadas a
 * camas las hace el procesador, fuera de la transacción del evento.
 */
public class ReaccionDeSolicitudes {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public ReaccionDeSolicitudes(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    /** Devuelve las advertencias para el evento: un box distinto del asignado (D41). */
    public List<String> alIniciarAtencion(Persona persona, Instant hora, String eventId) {
        Optional<SolicitudBox> encontrada = urgenciaRepositoryPort.findSolicitud(persona.pacienteId());
        if (encontrada.isEmpty()) {
            return List.of();
        }
        SolicitudBox solicitud = encontrada.get();
        return switch (solicitud.situacion()) {
            case SOLICITADA -> {
                // Nunca se llamó a camas con su clave: no hay nada que liberar.
                guardar(
                        solicitud.cancelar().sinReserva(),
                        hora,
                        eventId,
                        "solicitud de box cancelada: la atención comenzó");
                yield List.of();
            }
            case EN_CURSO, PENDIENTE -> {
                guardar(
                        solicitud.cancelarYVerificar(),
                        hora,
                        eventId,
                        "solicitud de box cancelada: la atención comenzó; se verificará si camas alcanzó a asignar");
                yield List.of();
            }
            case ASIGNADA -> boxDistinto(solicitud, persona, hora, eventId);
            case CANCELADA -> List.of();
        };
    }

    /** Al egresar, el box que dio camas queda por liberar (FR20). */
    public void alEgresar(Persona persona, Instant hora, String eventId) {
        urgenciaRepositoryPort
                .findSolicitud(persona.pacienteId())
                .filter(solicitud -> solicitud.box() != null && solicitud.liberacion() == null)
                .ifPresent(solicitud -> guardar(
                        solicitud.conLiberacion(Liberacion.POR_LIBERAR),
                        hora,
                        eventId,
                        solicitud.box() + " por liberar: la persona egresó"));
    }

    private List<String> boxDistinto(SolicitudBox solicitud, Persona persona, Instant hora, String eventId) {
        if (solicitud.box().equals(persona.box())) {
            return List.of();
        }
        guardar(
                solicitud.conLiberacion(Liberacion.POR_LIBERAR),
                hora,
                eventId,
                solicitud.box() + " por liberar: la atención comenzó en " + persona.box());
        return List.of(persona.box() + " es distinto del box asignado " + solicitud.box());
    }

    private void guardar(SolicitudBox solicitud, Instant hora, String eventId, String detalle) {
        urgenciaRepositoryPort.saveSolicitud(solicitud);
        urgenciaRepositoryPort.saveHistorial(
                new EntradaHistorial(solicitud.pacienteId(), hora, TipoEntrada.BOX, detalle, eventId));
    }
}
