package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cl.urgencia.domain.UrgenciaConCamas;
import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.MotivoPendiente;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoAlerta;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Caída de dos horas y reinicio a mitad de una solicitud (T29, CA9 y D13), con la hora técnica simulada. */
// Un error que deje al procesador en un ciclo sin fin debe fallar, no colgar la compilación.
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class CaidaDeCamasTest {

    private final UrgenciaConCamas urgencia = new UrgenciaConCamas(4);

    @Test
    void ca9TrasDosHorasDeCaidaNadieSePierdeYLasPendientesRecibenBoxEnOrdenSegunHayaBoxes() {
        urgencia.enEspera("PAC-A", "20:00", 4);
        urgencia.enEspera("PAC-B", "20:05", 3);
        urgencia.enEspera("PAC-C", "20:10", 2);
        urgencia.enEspera("PAC-D", "20:15", 3);
        urgencia.enEspera("PAC-E", "20:20", 5);
        urgencia.enEspera("PAC-F", "20:25", 1);
        urgencia.camas.caer();
        // El jefe de turno pide box para cada siguiente; la cola de las 20:25 es F, C, B, D, A, E.
        for (String pacienteId : List.of("PAC-F", "PAC-C", "PAC-B", "PAC-D", "PAC-A", "PAC-E")) {
            urgencia.pedir(pacienteId);
        }

        Instant fin = urgencia.reloj.instant().plus(Duration.ofHours(2));
        int pasadas = procesarHasta(fin);
        urgencia.camas.levantar();
        procesarHasta(urgencia.reloj.instant().plus(Duration.ofMinutes(2)));

        List<SolicitudBox> solicitudes = urgencia.repository.findSolicitudes();
        assertThat(solicitudes).hasSize(6);
        assertThat(urgencia.repository.findEnEspera()).hasSize(6); // nadie salió de la cola
        // Cada pasada son 3 intentos (1,5 s) más la pausa, que crece de 5 a 60 s: unas 120 en dos horas, no miles.
        assertThat(pasadas).isBetween(110, 125);
        // 4 boxes: los primeros 4 de la cola, en ese orden, sin repetir.
        assertThat(solicitudes.stream().filter(s -> s.box() != null).map(s -> s.pacienteId() + "=" + s.box()))
                .containsExactlyInAnyOrder("PAC-F=BOX-1", "PAC-C=BOX-2", "PAC-B=BOX-3", "PAC-D=BOX-4");
        assertThat(urgencia.camas.boxPorClave().values())
                .doesNotHaveDuplicates()
                .hasSize(4);
        assertThat(urgencia.solicitud("PAC-A").motivo()).isEqualTo(MotivoPendiente.SIN_BOXES);
        assertThat(urgencia.solicitud("PAC-E").situacion()).isEqualTo(SituacionSolicitud.PENDIENTE);
        // Una sola alerta por persona en toda la caída.
        assertThat(urgencia.repository.findAlertas())
                .filteredOn(alerta -> alerta.tipo() == TipoAlerta.PENDIENTE_BOX)
                .extracting(Alerta::pacienteIds)
                .hasSize(6)
                .doesNotHaveDuplicates();

        // Al liberar un box, la siguiente pendiente lo recibe.
        urgencia.evento("PAC-F", "inicio_atencion", "22:30", null, "BOX-1");
        urgencia.evento("PAC-F", "alta", "22:40", null, null);
        urgencia.procesarTodo();
        assertThat(urgencia.solicitud("PAC-A").box()).isEqualTo("BOX-1");
    }

    @Test
    void siElServicioCaeAMitadDeUnaSolicitudOtroLaRetomaConLaMismaClave() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.despuesDeLlamar(() -> {
            throw new IllegalStateException("el servicio se cae con la respuesta en camino");
        });

        assertThatThrownBy(() -> urgencia.procesador().procesarSiguiente()).isInstanceOf(IllegalStateException.class);
        urgencia.camas.despuesDeLlamar(() -> {});
        assertThat(urgencia.solicitud("PAC-1").situacion()).isEqualTo(SituacionSolicitud.EN_CURSO);

        // Reiniciado: mientras la reserva sigue vigente nadie la toma; al vencer, se retoma.
        urgencia.reloj.avanzar(Duration.ofSeconds(14));
        assertThat(urgencia.procesador().procesarSiguiente()).isFalse();
        urgencia.reloj.avanzar(Duration.ofSeconds(1));
        urgencia.procesarTodo();

        assertThat(urgencia.solicitud("PAC-1").box()).isEqualTo("BOX-1");
        assertThat(urgencia.camas.boxPorClave()).hasSize(1);
        String clave = urgencia.solicitud("PAC-1").clave();
        assertThat(urgencia.camas.llamadas()).containsExactly("asignar " + clave, "asignar " + clave);
    }

    /** Procesa como el procesador periódico: si no hay trabajo, espera un segundo. Devuelve cuántas pasadas hubo. */
    private int procesarHasta(Instant fin) {
        int pasadas = 0;
        while (urgencia.reloj.instant().isBefore(fin)) {
            int antes = urgencia.camas.llamadas().size();
            if (!urgencia.procesador().procesarSiguiente()) {
                urgencia.reloj.avanzar(Duration.ofSeconds(1));
            } else if (urgencia.camas.llamadas().size() > antes) {
                pasadas++;
            }
        }
        return pasadas;
    }
}
