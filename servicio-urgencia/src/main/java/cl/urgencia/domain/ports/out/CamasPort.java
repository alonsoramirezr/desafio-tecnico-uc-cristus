package cl.urgencia.domain.ports.out;

import cl.urgencia.domain.model.RespuestaCamas;

/** El sistema de camas. Cada llamada espera como máximo el tiempo configurado (FR14). */
public interface CamasPort {

    RespuestaCamas asignar(String pacienteId, String clave);

    /** Libera el box de la clave, si tiene, y la anula (D50). */
    RespuestaCamas liberar(String clave);

    /** Las asignaciones vigentes, para saber si una llamada sin respuesta alcanzó a asignar (D60). */
    EstadoDeCamas consultarEstado();
}
