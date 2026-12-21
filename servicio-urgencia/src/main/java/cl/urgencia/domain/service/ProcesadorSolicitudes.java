package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EstadoCamas;
import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.Liberacion;
import cl.urgencia.domain.model.MotivoPendiente;
import cl.urgencia.domain.model.OperacionCamas;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.PoliticaCamas;
import cl.urgencia.domain.model.RespuestaCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.in.ProcesadorUseCase;
import cl.urgencia.domain.ports.out.CamasPort;
import cl.urgencia.domain.ports.out.EsperaPort;
import cl.urgencia.domain.ports.out.EstadoDeCamas;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.TransaccionPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Atiende las solicitudes de box de a una y por prioridad (T24, T26 a T28; FR14 a FR20, FR30, FR31 y FR34).
 *
 * <p>Cada trabajo tiene tres pasos, cada uno en su propia transacción salvo la llamada: reservar el trabajo con el
 * procesamiento bloqueado, llamar a camas sin transacción abierta, y anotar el resultado. Si el servicio se cae entre
 * medio, la reserva vence y otro procesador retoma la solicitud con la misma clave (D13).
 *
 * <p>Las liberaciones van primero, para que un box liberado esté disponible. Después, la primera persona de la cola
 * con solicitud nueva o pendiente recibe hasta 3 intentos. Si queda sin box, la pasada se detiene: las solicitudes
 * nuevas pasan a pendientes y todas esperan la pausa compartida, que se duplica hasta el máximo (D55 a D57).
 */
public class ProcesadorSolicitudes implements ProcesadorUseCase {

    private static final System.Logger log = System.getLogger(ProcesadorSolicitudes.class.getName());

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final CamasPort camasPort;
    private final TransaccionPort transaccionPort;
    private final EsperaPort esperaPort;
    private final Clock relojTecnico;
    private final RelojUrgenciaPort relojUrgenciaPort;
    private final TiemposObjetivo tiemposObjetivo;
    private final PoliticaCamas politica;

    public ProcesadorSolicitudes(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            CamasPort camasPort,
            TransaccionPort transaccionPort,
            EsperaPort esperaPort,
            Clock relojTecnico,
            RelojUrgenciaPort relojUrgenciaPort,
            TiemposObjetivo tiemposObjetivo,
            PoliticaCamas politica) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.camasPort = camasPort;
        this.transaccionPort = transaccionPort;
        this.esperaPort = esperaPort;
        this.relojTecnico = relojTecnico;
        this.relojUrgenciaPort = relojUrgenciaPort;
        this.tiemposObjetivo = tiemposObjetivo;
        this.politica = politica;
    }

    @Override
    public boolean procesarSiguiente() {
        Optional<Trabajo> trabajo = transaccionPort.ejecutar(this::reservarTrabajo);
        if (trabajo.isEmpty()) {
            return false;
        }
        switch (trabajo.get()) {
            case Trabajo.Asignar asignar -> asignar(asignar.solicitud());
            case Trabajo.Verificar verificar -> verificar(verificar.solicitud());
            case Trabajo.Liberar liberar -> liberar(liberar.solicitud());
        }
        return true;
    }

    private sealed interface Trabajo {
        record Asignar(SolicitudBox solicitud) implements Trabajo {}

        record Verificar(SolicitudBox solicitud) implements Trabajo {}

        record Liberar(SolicitudBox solicitud) implements Trabajo {}
    }

    // ---- Paso 1: reservar el siguiente trabajo ----

    private Optional<Trabajo> reservarTrabajo() {
        urgenciaRepositoryPort.bloquearProcesamiento();
        Instant ahora = relojTecnico.instant();
        List<SolicitudBox> solicitudes = urgenciaRepositoryPort.findSolicitudes();
        if (solicitudes.stream().anyMatch(solicitud -> solicitud.reservadaEn(ahora))) {
            return Optional.empty(); // otro trabajo en curso: de a uno (D20)
        }
        Instant hasta = ahora.plus(politica.reserva());
        EstadoCamas estado = urgenciaRepositoryPort.findEstadoCamas(politica.pausaInicial());
        boolean pausaVencida = estado.pausaVencida(ahora);
        if (estado.permiteLiberar(ahora)) {
            Optional<SolicitudBox> porLiberar = solicitudes.stream()
                    .filter(solicitud -> solicitud.liberacion() == Liberacion.VERIFICAR
                            || solicitud.liberacion() == Liberacion.POR_LIBERAR)
                    .findFirst();
            if (porLiberar.isPresent()) {
                SolicitudBox reservada = porLiberar.get().reservarLiberacion(hasta);
                urgenciaRepositoryPort.saveSolicitud(reservada);
                return Optional.of(
                        reservada.liberacion() == Liberacion.VERIFICAR
                                ? new Trabajo.Verificar(reservada)
                                : new Trabajo.Liberar(reservada));
            }
        }
        List<SolicitudBox> candidatas = enOrdenDeCola(solicitudes.stream()
                .filter(solicitud -> solicitud.esperaBox(ahora))
                .toList());
        boolean hayNuevas = candidatas.stream().anyMatch(solicitud -> solicitud.esNueva(ahora));
        if (candidatas.isEmpty() || (!hayNuevas && !pausaVencida)) {
            return Optional.empty();
        }
        SolicitudBox primera = candidatas.getFirst().reservar(hasta);
        urgenciaRepositoryPort.saveSolicitud(primera);
        return Optional.of(new Trabajo.Asignar(primera));
    }

    /** Solo las de personas en espera, en el orden vigente de la cola (FR18 y FR34). */
    private List<SolicitudBox> enOrdenDeCola(List<SolicitudBox> solicitudes) {
        Optional<Instant> ahora = relojUrgenciaPort.ahora();
        if (ahora.isEmpty() || solicitudes.isEmpty()) {
            return List.of();
        }
        Cola cola = Cola.en(ahora.get(), urgenciaRepositoryPort.findEnEspera(), tiemposObjetivo);
        Map<String, Integer> posicion = new HashMap<>();
        for (int i = 0; i < cola.personas().size(); i++) {
            posicion.put(cola.personas().get(i).persona().pacienteId(), i);
        }
        return solicitudes.stream()
                .filter(solicitud -> posicion.containsKey(solicitud.pacienteId()))
                .sorted(Comparator.comparing(solicitud -> posicion.get(solicitud.pacienteId())))
                .toList();
    }

    // ---- Paso 2: llamar a camas, sin transacción ----

    private void asignar(SolicitudBox solicitud) {
        RespuestaCamas respuesta = null;
        for (int numero = 1; numero <= politica.intentos(); numero++) {
            if (numero > 1) {
                esperaPort.esperar(politica.pausaAntesDe(numero));
                if (fueCancelada(solicitud.pacienteId())) {
                    break; // la atención comenzó: se detienen los reintentos (FR30)
                }
            }
            respuesta = llamar(
                    OperacionCamas.ASIGNAR,
                    solicitud,
                    numero,
                    () -> camasPort.asignar(solicitud.pacienteId(), solicitud.clave()));
            if (!respuesta.resultado().reintentable()) {
                break;
            }
        }
        RespuestaCamas ultima = respuesta;
        transaccionPort.ejecutar(() -> {
            anotarAsignacion(solicitud.pacienteId(), ultima);
            return null;
        });
    }

    private void verificar(SolicitudBox solicitud) {
        Instant inicio = relojTecnico.instant();
        EstadoDeCamas estado = camasPort.consultarEstado();
        registrarIntento(OperacionCamas.ESTADO, solicitud, 1, estado.resultado(), inicio);
        transaccionPort.ejecutar(() -> {
            anotarVerificacion(solicitud.pacienteId(), estado);
            return null;
        });
    }

    private void liberar(SolicitudBox solicitud) {
        RespuestaCamas respuesta = null;
        for (int numero = 1; numero <= politica.intentos(); numero++) {
            if (numero > 1) {
                esperaPort.esperar(politica.pausaAntesDe(numero));
            }
            respuesta = llamar(OperacionCamas.LIBERAR, solicitud, numero, () -> camasPort.liberar(solicitud.clave()));
            if (!respuesta.resultado().reintentable()) {
                break;
            }
        }
        RespuestaCamas ultima = respuesta;
        transaccionPort.ejecutar(() -> {
            anotarLiberacion(solicitud.pacienteId(), ultima);
            return null;
        });
    }

    private RespuestaCamas llamar(
            OperacionCamas operacion, SolicitudBox solicitud, int numero, Supplier<RespuestaCamas> llamada) {
        Instant inicio = relojTecnico.instant();
        RespuestaCamas respuesta = llamada.get();
        registrarIntento(operacion, solicitud, numero, respuesta.resultado(), inicio);
        return respuesta;
    }

    /** Cada llamada queda en el log y en las métricas (FR27, FR38 y D62). */
    private void registrarIntento(
            OperacionCamas operacion, SolicitudBox solicitud, int numero, ResultadoCamas resultado, Instant inicio) {
        Instant fin = relojTecnico.instant();
        long ms = Duration.between(inicio, fin).toMillis();
        IntentoCamas intento =
                new IntentoCamas(fin, operacion, solicitud.pacienteId(), solicitud.clave(), numero, resultado, ms);
        transaccionPort.ejecutar(() -> {
            urgenciaRepositoryPort.saveIntento(intento);
            return null;
        });
        System.Logger.Level nivel = switch (resultado) {
            case ASIGNADO, LIBERADO, CONSULTADO -> System.Logger.Level.INFO;
            case INESPERADA, CLAVE_LIBERADA -> System.Logger.Level.ERROR;
            default -> System.Logger.Level.WARNING;
        };
        log.log(
                nivel,
                "paciente={0} camas operacion={1} intento={2} resultado={3} ms={4}",
                solicitud.pacienteId(),
                operacion,
                numero,
                resultado,
                ms);
    }

    private boolean fueCancelada(String pacienteId) {
        return transaccionPort.ejecutar(() -> urgenciaRepositoryPort
                .findSolicitud(pacienteId)
                .map(solicitud -> solicitud.situacion() == SituacionSolicitud.CANCELADA)
                .orElse(true));
    }

    // ---- Paso 3: anotar el resultado ----

    private void anotarAsignacion(String pacienteId, RespuestaCamas respuesta) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        SolicitudBox solicitud =
                urgenciaRepositoryPort.findSolicitud(pacienteId).orElseThrow();
        if (solicitud.situacion() == SituacionSolicitud.CANCELADA) {
            resolverCancelada(solicitud, respuesta);
            return;
        }
        switch (respuesta.resultado()) {
            case ASIGNADO -> {
                urgenciaRepositoryPort.saveSolicitud(solicitud.asignar(respuesta.box()));
                anotarHistorial(pacienteId, "box asignado: " + respuesta.box());
                urgenciaRepositoryPort.saveAviso(Aviso.boxAsignado(horaUrgencia(), pacienteId, respuesta.box()));
                camasRespondio();
            }
            case CLAVE_LIBERADA -> {
                // Solo ocurre si la clave ya se anuló: la solicitud no puede volver a asignar.
                urgenciaRepositoryPort.saveSolicitud(solicitud.cancelar().sinReserva());
                anotarHistorial(pacienteId, "solicitud de box cancelada: la clave ya estaba liberada");
            }
            default -> quedanSinBox(solicitud, motivoDe(respuesta.resultado()));
        }
    }

    /** La persona y las solicitudes nuevas quedan pendientes, y todas esperan la pausa compartida (D56). */
    private void quedanSinBox(SolicitudBox solicitud, MotivoPendiente motivo) {
        dejarPendiente(solicitud, motivo, "pendiente de box: " + motivo.descripcion());
        for (SolicitudBox otra : urgenciaRepositoryPort.findSolicitudes()) {
            if (otra.situacion() == SituacionSolicitud.SOLICITADA) {
                dejarPendiente(
                        otra,
                        motivo,
                        "pendiente de box sin intentar: " + motivo.descripcion() + " para alguien antes en la cola");
            }
        }
        camasNoRespondio(motivo != MotivoPendiente.SIN_BOXES);
    }

    /** La alerta se emite una sola vez por persona (D25 y D58). */
    private void dejarPendiente(SolicitudBox solicitud, MotivoPendiente motivo, String detalle) {
        SolicitudBox pendiente = solicitud.dejarPendiente(motivo);
        if (!solicitud.alertada()) {
            Alerta alerta = Alerta.pendienteBox(horaUrgencia(), solicitud.pacienteId(), motivo);
            urgenciaRepositoryPort.saveAlerta(alerta);
            urgenciaRepositoryPort.saveAviso(Aviso.de(alerta));
            anotarHistorial(solicitud.pacienteId(), detalle);
            urgenciaRepositoryPort.saveHistorial(new EntradaHistorial(
                    solicitud.pacienteId(), horaUrgencia(), TipoEntrada.ALERTA, alerta.detalle(), null));
            pendiente = pendiente.alertar();
        }
        urgenciaRepositoryPort.saveSolicitud(pendiente);
    }

    /** La atención comenzó mientras se llamaba: con la respuesta se sabe qué liberar; sin ella, se consulta (D60). */
    private void resolverCancelada(SolicitudBox solicitud, RespuestaCamas respuesta) {
        if (respuesta != null && respuesta.resultado() == ResultadoCamas.ASIGNADO) {
            resolverBox(solicitud, respuesta.box());
        } else {
            urgenciaRepositoryPort.saveSolicitud(solicitud.conLiberacion(Liberacion.VERIFICAR));
        }
    }

    private void anotarVerificacion(String pacienteId, EstadoDeCamas estado) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        SolicitudBox solicitud =
                urgenciaRepositoryPort.findSolicitud(pacienteId).orElseThrow();
        if (estado.resultado() != ResultadoCamas.CONSULTADO) {
            urgenciaRepositoryPort.saveSolicitud(solicitud.conLiberacion(Liberacion.VERIFICAR));
            camasNoRespondio(true);
            return;
        }
        resolverBox(solicitud, estado.boxesPorClave().get(solicitud.clave()));
        camasRespondio();
    }

    /**
     * Conserva el box solo si es el mismo de la atención en curso; si no, lo libera. Sin box, igual libera la clave para
     * anularla, así una llamada atrasada no puede asignar (D50 y D60).
     */
    private void resolverBox(SolicitudBox solicitud, String box) {
        Persona persona =
                urgenciaRepositoryPort.findPersona(solicitud.pacienteId()).orElseThrow();
        boolean mismoBoxDeLaAtencion =
                box != null && persona.estado() == Estado.EN_ATENCION && box.equals(persona.box());
        if (mismoBoxDeLaAtencion) {
            urgenciaRepositoryPort.saveSolicitud(solicitud.conBox(box).conLiberacion(null));
            anotarHistorial(solicitud.pacienteId(), "camas asignó " + box + ", el mismo de la atención: se conserva");
            return;
        }
        urgenciaRepositoryPort.saveSolicitud(solicitud.conBox(box).conLiberacion(Liberacion.POR_LIBERAR));
        if (box == null) {
            anotarHistorial(solicitud.pacienteId(), "camas no asignó box: la clave queda por anular");
            return;
        }
        anotarHistorial(solicitud.pacienteId(), box + " por liberar: camas lo asignó, pero la atención es en otro box");
        if (persona.estado() == Estado.EN_ATENCION) {
            urgenciaRepositoryPort.saveHistorial(new EntradaHistorial(
                    solicitud.pacienteId(),
                    horaUrgencia(),
                    TipoEntrada.ADVERTENCIA,
                    persona.box() + " es distinto del box asignado " + box,
                    null));
        }
    }

    private void anotarLiberacion(String pacienteId, RespuestaCamas respuesta) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        SolicitudBox solicitud =
                urgenciaRepositoryPort.findSolicitud(pacienteId).orElseThrow();
        if (respuesta.resultado() != ResultadoCamas.LIBERADO) {
            urgenciaRepositoryPort.saveSolicitud(solicitud.conLiberacion(Liberacion.POR_LIBERAR));
            camasNoRespondio(true);
            return;
        }
        urgenciaRepositoryPort.saveSolicitud(solicitud.conLiberacion(Liberacion.LIBERADA));
        anotarHistorial(
                pacienteId,
                respuesta.box() == null ? "clave anulada en camas" : respuesta.box() + " liberado en camas");
        camasRespondio(); // un box libre: las personas pendientes se reintentan de inmediato (D57)
    }

    // ---- Pausa compartida ----

    /** Camas respondió: la pausa vuelve a la inicial y se sigue de inmediato. */
    private void camasRespondio() {
        urgenciaRepositoryPort.saveEstadoCamas(new EstadoCamas(politica.pausaInicial(), null, false));
    }

    /** Camas no respondió o no tiene boxes: se espera la pausa actual y la siguiente será el doble, hasta el máximo. */
    private void camasNoRespondio(boolean sinRespuesta) {
        EstadoCamas estado = urgenciaRepositoryPort.findEstadoCamas(politica.pausaInicial());
        urgenciaRepositoryPort.saveEstadoCamas(new EstadoCamas(
                politica.siguientePausa(estado.pausa()), relojTecnico.instant().plus(estado.pausa()), sinRespuesta));
    }

    private static MotivoPendiente motivoDe(ResultadoCamas resultado) {
        return switch (resultado) {
            case SIN_BOXES -> MotivoPendiente.SIN_BOXES;
            case FALLA, DEMORA, SIN_CONEXION -> MotivoPendiente.NO_RESPONDE;
            default -> MotivoPendiente.RESPUESTA_INESPERADA;
        };
    }

    private void anotarHistorial(String pacienteId, String detalle) {
        urgenciaRepositoryPort.saveHistorial(
                new EntradaHistorial(pacienteId, horaUrgencia(), TipoEntrada.BOX, detalle, null));
    }

    /** Las alertas y el historial usan la hora de la urgencia, igual que las demás (D39). */
    private Instant horaUrgencia() {
        return relojUrgenciaPort.ahora().orElseGet(relojTecnico::instant);
    }
}
