package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.UrgenciaConCamas;
import cl.urgencia.domain.model.Metricas;
import cl.urgencia.domain.model.OperacionCamas;
import cl.urgencia.domain.model.ResultadoCamas;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Las métricas de un escenario conocido (T30 y FR27). */
// Un error que deje al procesador en un ciclo sin fin debe fallar, no colgar la compilación.
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class MetricasServiceImplTest {

    @Test
    void losNumerosCoincidenConUnEscenarioConocido() {
        UrgenciaConCamas urgencia = new UrgenciaConCamas(1);
        urgencia.enEspera("PAC-1", "09:00", 2);
        urgencia.enEspera("PAC-2", "09:01", 3);
        urgencia.enEspera("PAC-3", "09:02", 4);
        // PAC-1: falla, demora y box. PAC-2: sin boxes. PAC-3 queda pendiente sin intentar.
        urgencia.camas.programar(ResultadoCamas.FALLA, ResultadoCamas.DEMORA);
        urgencia.pedir("PAC-1");
        urgencia.procesarTodo();
        urgencia.pedir("PAC-2");
        urgencia.pedir("PAC-3");
        urgencia.procesarTodo();
        // PAC-1 egresa con camas caído una vez al liberar.
        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        urgencia.evento("PAC-1", "alta", "11:30", null, null); // a las 11:30 PAC-2 excedió sus 60 min
        urgencia.camas.programar(ResultadoCamas.SIN_CONEXION);
        urgencia.procesarTodo();

        Metricas metricas = new MetricasServiceImpl(urgencia.repository).calcular();

        // asignar: PAC-1 x3 (falla, demora, box) y PAC-2 sin boxes. Tras la liberación, PAC-2 recibe box y se sigue
        // de inmediato con PAC-3, otra vez sin boxes.
        assertThat(metricas.porOperacion().get(OperacionCamas.ASIGNAR))
                .isEqualTo(new Metricas.PorOperacion(6, 2, 1, 1, 2, 2));
        // liberar: sin conexión y luego liberado.
        assertThat(metricas.porOperacion().get(OperacionCamas.LIBERAR))
                .isEqualTo(new Metricas.PorOperacion(2, 1, 1, 0, 0, 1));
        assertThat(metricas.personasPendientes()).isEqualTo(1); // PAC-3: no quedan boxes
        assertThat(metricas.personasQueExcedieronObjetivo())
                .isEqualTo(2); // a las 11:30, PAC-2 (C3, 149 min) y PAC-3 (C4, 148 min)
    }
}
