package cl.urgencia.domain.service;

import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.Evento;
import cl.urgencia.domain.model.PedidoBox;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.domain.ports.in.SolicitudUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.TransaccionPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Pedir box solo deja la solicitud guardada; el procesador llama a camas después (FR19, FR33 y D-1). */
public class SolicitudServiceImpl implements SolicitudUseCase {

    private static final String PREFIJO_CLAVE = "box-";

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;
    private final TransaccionPort transaccionPort;
    private final Clock relojTecnico;
    private final RelojUrgenciaPort relojUrgenciaPort;
    private final TiemposObjetivo tiemposObjetivo;

    public SolicitudServiceImpl(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TransaccionPort transaccionPort,
            Clock relojTecnico,
            RelojUrgenciaPort relojUrgenciaPort,
            TiemposObjetivo tiemposObjetivo) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
        this.transaccionPort = transaccionPort;
        this.relojTecnico = relojTecnico;
        this.relojUrgenciaPort = relojUrgenciaPort;
        this.tiemposObjetivo = tiemposObjetivo;
    }

    @Override
    public PedidoBox pedir(String pacienteId) {
        if (pacienteId == null || !pacienteId.matches(Evento.FORMATO_CODIGO)) {
            return new PedidoBox.Invalido(
                    "paciente_id debe tener de 1 a 50 letras, números o guiones", "PACIENTE_ID_INVALIDO");
        }
        return transaccionPort.ejecutar(() -> pedirConBloqueo(pacienteId));
    }

    /** Con el procesamiento bloqueado: dos pedidos simultáneos no crean dos solicitudes ni toman a otra persona. */
    private PedidoBox pedirConBloqueo(String pacienteId) {
        urgenciaRepositoryPort.bloquearProcesamiento();
        Optional<SolicitudBox> existente = urgenciaRepositoryPort.findSolicitud(pacienteId);
        if (existente.isPresent()) {
            return new PedidoBox.Existente(existente.get());
        }
        Optional<String> siguiente = siguienteSinSolicitud();
        if (siguiente.isEmpty() || !siguiente.get().equals(pacienteId)) {
            return new PedidoBox.NoEsLaSiguiente(siguiente.orElse(null));
        }
        SolicitudBox nueva = SolicitudBox.nueva(pacienteId, PREFIJO_CLAVE + UUID.randomUUID(), relojTecnico.instant());
        urgenciaRepositoryPort.saveSolicitud(nueva);
        urgenciaRepositoryPort.saveHistorial(new EntradaHistorial(
                pacienteId, relojUrgenciaPort.ahora().orElseThrow(), TipoEntrada.BOX, "box solicitado", null));
        return new PedidoBox.Creada(nueva);
    }

    /** La primera de la cola que todavía no tiene solicitud (FR13). */
    private Optional<String> siguienteSinSolicitud() {
        Optional<Instant> ahora = relojUrgenciaPort.ahora();
        if (ahora.isEmpty()) {
            return Optional.empty();
        }
        Set<String> conSolicitud = urgenciaRepositoryPort.findSolicitudes().stream()
                .map(SolicitudBox::pacienteId)
                .collect(Collectors.toSet());
        return Cola.en(ahora.get(), urgenciaRepositoryPort.findEnEspera(), tiemposObjetivo).personas().stream()
                .map(enCola -> enCola.persona().pacienteId())
                .filter(pacienteId -> !conSolicitud.contains(pacienteId))
                .findFirst();
    }

    @Override
    public Result<List<SolicitudBox>> listar(String situacion) {
        List<SolicitudBox> todas = urgenciaRepositoryPort.findSolicitudes();
        if (situacion == null) {
            return Result.ok(todas);
        }
        Optional<SituacionSolicitud> filtro = Arrays.stream(SituacionSolicitud.values())
                .filter(conocida -> conocida.name().equals(situacion))
                .findFirst();
        if (filtro.isEmpty()) {
            return Result.fail("la situación no existe", "SITUACION_DESCONOCIDA");
        }
        return Result.ok(todas.stream()
                .filter(solicitud -> solicitud.situacion() == filtro.get())
                .toList());
    }
}
