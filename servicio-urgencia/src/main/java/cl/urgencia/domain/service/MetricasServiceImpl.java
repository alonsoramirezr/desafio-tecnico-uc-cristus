package cl.urgencia.domain.service;

import cl.urgencia.domain.model.IntentoCamas;
import cl.urgencia.domain.model.Metricas;
import cl.urgencia.domain.model.OperacionCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.ports.in.MetricasUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class MetricasServiceImpl implements MetricasUseCase {

    private final UrgenciaRepositoryPort urgenciaRepositoryPort;

    public MetricasServiceImpl(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        this.urgenciaRepositoryPort = urgenciaRepositoryPort;
    }

    @Override
    public Metricas calcular() {
        List<IntentoCamas> intentos = urgenciaRepositoryPort.findIntentos();
        Map<OperacionCamas, Metricas.PorOperacion> porOperacion = new EnumMap<>(OperacionCamas.class);
        for (OperacionCamas operacion : OperacionCamas.values()) {
            List<IntentoCamas> deLaOperacion = intentos.stream()
                    .filter(intento -> intento.operacion() == operacion)
                    .toList();
            porOperacion.put(operacion, resumir(deLaOperacion));
        }
        long pendientes = urgenciaRepositoryPort.findSolicitudes().stream()
                .filter(solicitud -> solicitud.situacion() == SituacionSolicitud.PENDIENTE)
                .count();
        long excedieron = urgenciaRepositoryPort.findAlertas().stream()
                .filter(alerta -> alerta.tipo() == TipoAlerta.TIEMPO_EXCEDIDO)
                .count();
        return new Metricas(porOperacion, pendientes, excedieron);
    }

    private static Metricas.PorOperacion resumir(List<IntentoCamas> intentos) {
        return new Metricas.PorOperacion(
                intentos.size(),
                intentos.stream().filter(intento -> intento.numero() > 1).count(),
                contar(intentos, ResultadoCamas.FALLA) + contar(intentos, ResultadoCamas.SIN_CONEXION),
                contar(intentos, ResultadoCamas.DEMORA),
                contar(intentos, ResultadoCamas.SIN_BOXES),
                contar(intentos, ResultadoCamas.ASIGNADO)
                        + contar(intentos, ResultadoCamas.LIBERADO)
                        + contar(intentos, ResultadoCamas.CONSULTADO));
    }

    private static long contar(List<IntentoCamas> intentos, ResultadoCamas resultado) {
        return intentos.stream()
                .filter(intento -> intento.resultado() == resultado)
                .count();
    }
}
