package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.UrgenciaConCamas;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.PedidoBox;
import cl.urgencia.domain.model.SituacionSolicitud;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Pedir box para la siguiente persona (T25, FR13, FR35 y D21). */
// Un error que deje al procesador en un ciclo sin fin debe fallar, no colgar la compilación.
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class SolicitudServiceImplTest {

    private final UrgenciaConCamas urgencia = new UrgenciaConCamas(8);

    @Test
    void laSiguienteDeLaColaRecibeUnaSolicitudNuevaSinLlamarACamas() {
        urgencia.enEspera("PAC-1", "09:00", 3);

        PedidoBox pedido = urgencia.pedir("PAC-1");

        assertThat(pedido).isInstanceOf(PedidoBox.Creada.class);
        PedidoBox.Creada creada = (PedidoBox.Creada) pedido;
        assertThat(creada.solicitud().situacion()).isEqualTo(SituacionSolicitud.SOLICITADA);
        assertThat(creada.solicitud().clave()).matches("box-[0-9a-f-]{36}");
        assertThat(urgencia.camas.llamadas()).isEmpty();
        assertThat(urgencia.repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::detalle)
                .endsWith("box solicitado");
    }

    @Test
    void pedirDeNuevoDevuelveLaMismaSolicitud() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        PedidoBox.Creada creada = (PedidoBox.Creada) urgencia.pedir("PAC-1");

        PedidoBox repetido = urgencia.pedir("PAC-1");

        assertThat(repetido).isEqualTo(new PedidoBox.Existente(creada.solicitud()));
        assertThat(urgencia.repository.findSolicitudes()).hasSize(1);
    }

    @Test
    void siNoEsLaSiguienteSeIndicaQuienSigue() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.enEspera("PAC-2", "09:01", 2);

        assertThat(urgencia.pedir("PAC-1")).isEqualTo(new PedidoBox.NoEsLaSiguiente("PAC-2"));
        urgencia.pedir("PAC-2");
        // Quien ya pidió sigue en la cola, pero la siguiente es la primera sin solicitud.
        assertThat(urgencia.pedir("PAC-1")).isInstanceOf(PedidoBox.Creada.class);
        assertThat(urgencia.pedir("PAC-3")).isEqualTo(new PedidoBox.NoEsLaSiguiente(null));
        assertThat(urgencia.repository.findSolicitudes()).hasSize(2);
    }

    @Test
    void unCodigoInvalidoSeRechaza() {
        assertThat(urgencia.pedir("PAC 1")).isInstanceOf(PedidoBox.Invalido.class);
        assertThat(urgencia.pedir(null)).isInstanceOf(PedidoBox.Invalido.class);
    }
}
