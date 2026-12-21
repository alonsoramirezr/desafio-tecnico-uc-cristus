package cl.urgencia.domain.ports.in;

import cl.urgencia.domain.model.Metricas;

public interface MetricasUseCase {

    /** Calculadas desde lo guardado, así se conservan tras reiniciar (FR27 y F2). */
    Metricas calcular();
}
