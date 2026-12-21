package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import cl.urgencia.domain.UrgenciaConCamas;
import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.EstadoCamas;
import cl.urgencia.domain.model.Liberacion;
import cl.urgencia.domain.model.MotivoPendiente;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.ResultadoCamas;
import cl.urgencia.domain.model.SituacionSolicitud;
import cl.urgencia.domain.model.SolicitudBox;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Reintentos y pausas (T24), procesador (T26), recuperación (T27) y liberaciones (T28). */
// Un error que deje al procesador en un ciclo sin fin debe fallar, no colgar la compilación.
@Timeout(value = 10, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class ProcesadorSolicitudesTest {

    private UrgenciaConCamas urgencia = new UrgenciaConCamas(8);

    // ---- T24: reintentos ----

    @Test
    void ca5FallaFallaExitoDejaUnSoloBoxConLaMismaClave() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.programar(ResultadoCamas.FALLA, ResultadoCamas.FALLA);
        Instant inicio = urgencia.reloj.instant();

        urgencia.procesarTodo();

        SolicitudBox solicitud = urgencia.solicitud("PAC-1");
        assertThat(solicitud.situacion()).isEqualTo(SituacionSolicitud.ASIGNADA);
        assertThat(solicitud.box()).isEqualTo("BOX-1");
        String clave = solicitud.clave();
        assertThat(urgencia.camas.llamadas())
                .containsExactly("asignar " + clave, "asignar " + clave, "asignar " + clave);
        assertThat(urgencia.camas.boxPorClave()).containsExactly(Map.entry(clave, "BOX-1"));
        // 0,5 s antes del segundo intento y 1 s antes del tercero.
        assertThat(Duration.between(inicio, urgencia.reloj.instant())).isEqualTo(Duration.ofMillis(1500));
        assertThat(urgencia.repository.findAlertas()).isEmpty();
        assertThat(urgencia.repository.findAvisosDespuesDe(0))
                .extracting(
                        emitido -> emitido.aviso().tipo(),
                        emitido -> emitido.aviso().detalle())
                .containsExactly(tuple("BOX_ASIGNADO", "BOX-1 asignado a PAC-1"));
    }

    @Test
    void sinBoxesNoSeReintentaYQuedaPendienteConEseMotivo() {
        urgencia = new UrgenciaConCamas(0);
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");

        urgencia.procesarTodo();

        assertThat(urgencia.camas.llamadas()).hasSize(1);
        assertThat(urgencia.solicitud("PAC-1").situacion()).isEqualTo(SituacionSolicitud.PENDIENTE);
        assertThat(urgencia.solicitud("PAC-1").motivo()).isEqualTo(MotivoPendiente.SIN_BOXES);
        assertThat(urgencia.repository.findAlertas())
                .extracting(Alerta::tipo, Alerta::detalle)
                .containsExactly(tuple(TipoAlerta.PENDIENTE_BOX, "PAC-1 pendiente de box: no hay boxes libres"));
    }

    @Test
    void unaRespuestaInesperadaNoSeReintenta() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.programar(ResultadoCamas.INESPERADA);

        urgencia.procesarTodo();

        assertThat(urgencia.camas.llamadas()).hasSize(1);
        assertThat(urgencia.solicitud("PAC-1").motivo()).isEqualTo(MotivoPendiente.RESPUESTA_INESPERADA);
    }

    @Test
    void siLaAtencionComienzaEntreIntentosSeDetienenLosReintentos() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.caer();
        urgencia.camas.despuesDeLlamar(() -> urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-7"));

        urgencia.procesador().procesarSiguiente();

        assertThat(urgencia.camas.llamadas()).hasSize(1);
        assertThat(urgencia.solicitud("PAC-1").situacion()).isEqualTo(SituacionSolicitud.CANCELADA);
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.VERIFICAR);
        assertThat(urgencia.repository.findAlertas()).isEmpty();
    }

    // ---- T26: de a una, por prioridad, una alerta por persona ----

    @Test
    void ca6SiCamasNoRespondeLaPersonaQuedaPendienteYEnLaColaConUnaSolaAlerta() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.caer();

        urgencia.procesarTodo();
        urgencia.reloj.avanzar(Duration.ofSeconds(5));
        urgencia.procesarTodo();

        assertThat(urgencia.camas.llamadas()).hasSize(6);
        assertThat(urgencia.solicitud("PAC-1").situacion()).isEqualTo(SituacionSolicitud.PENDIENTE);
        assertThat(urgencia.solicitud("PAC-1").motivo()).isEqualTo(MotivoPendiente.NO_RESPONDE);
        assertThat(urgencia.repository.findEnEspera())
                .extracting(p -> p.pacienteId())
                .containsExactly("PAC-1");
        assertThat(urgencia.repository.findAlertas())
                .extracting(Alerta::tipo, Alerta::detalle)
                .containsExactly(tuple(TipoAlerta.PENDIENTE_BOX, "PAC-1 pendiente de box: camas no responde"));
        assertThat(urgencia.repository.findAvisosDespuesDe(0))
                .extracting(emitido -> emitido.aviso().tipo())
                .containsExactly("PENDIENTE_BOX");
    }

    @Test
    void laPasadaSeDetieneEnLaPrimeraSinBoxYLasDemasQuedanPendientesSinIntentar() {
        urgencia.enEspera("PAC-1", "09:00", 2);
        urgencia.enEspera("PAC-2", "09:01", 3);
        urgencia.pedir("PAC-1");
        urgencia.pedir("PAC-2");
        urgencia.camas.caer();

        urgencia.procesarTodo();

        String clave1 = urgencia.solicitud("PAC-1").clave();
        assertThat(urgencia.camas.llamadas()).containsOnly("asignar " + clave1).hasSize(3);
        assertThat(urgencia.solicitud("PAC-2").situacion()).isEqualTo(SituacionSolicitud.PENDIENTE);
        assertThat(urgencia.repository.findAlertas())
                .extracting(alerta -> alerta.pacienteIds().getFirst())
                .containsExactly("PAC-1", "PAC-2");
        assertThat(urgencia.repository.findHistorial("PAC-2"))
                .extracting(EntradaHistorial::detalle)
                .contains("pendiente de box sin intentar: camas no responde para alguien antes en la cola");
    }

    @Test
    void unaSolicitudNuevaSeIntentaSinEsperarLaPausa() {
        urgencia.enEspera("PAC-1", "09:00", 2);
        urgencia.enEspera("PAC-2", "09:01", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.caer();
        urgencia.procesarTodo();
        urgencia.camas.levantar();

        urgencia.pedir("PAC-2");
        urgencia.procesarTodo();

        // La pasada va en orden de cola: primero PAC-1, que estaba pendiente.
        assertThat(urgencia.solicitud("PAC-1").box()).isEqualTo("BOX-1");
        assertThat(urgencia.solicitud("PAC-2").box()).isEqualTo("BOX-2");
    }

    @Test
    void mientrasUnaSolicitudEstaEnCursoOtroProcesadorNoTomaOtra() {
        urgencia.enEspera("PAC-1", "09:00", 2);
        urgencia.enEspera("PAC-2", "09:01", 3);
        urgencia.pedir("PAC-1");
        urgencia.pedir("PAC-2");
        List<Boolean> otroProcesador = new ArrayList<>();
        // Mientras camas responde a PAC-1, otra instancia intenta procesar (D20).
        urgencia.camas.despuesDeLlamar(() -> {
            if (otroProcesador.isEmpty()) {
                otroProcesador.add(urgencia.procesador().procesarSiguiente());
            }
        });

        urgencia.procesador().procesarSiguiente();

        assertThat(otroProcesador).containsExactly(false);
        assertThat(urgencia.camas.llamadas())
                .containsExactly("asignar " + urgencia.solicitud("PAC-1").clave());
    }

    @Test
    void cadaIntentoQuedaRegistradoConSuNumeroYResultado() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.programar(ResultadoCamas.FALLA, ResultadoCamas.DEMORA);

        urgencia.procesarTodo();

        assertThat(urgencia.repository.findIntentos())
                .extracting(
                        intento -> intento.numero(), intento -> intento.resultado(), intento -> intento.pacienteId())
                .containsExactly(
                        tuple(1, ResultadoCamas.FALLA, "PAC-1"),
                        tuple(2, ResultadoCamas.DEMORA, "PAC-1"),
                        tuple(3, ResultadoCamas.ASIGNADO, "PAC-1"));
        assertThat(urgencia.repository.findIntentos().get(1).ms()).isEqualTo(3000);
    }

    // ---- T27: recuperación ----

    @Test
    void laPausaCompartidaVaDe5a60SegundosYVuelveA5CuandoCamasResponde() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.caer();
        List<Long> pausas = new ArrayList<>();

        for (int pasada = 0; pasada < 7; pasada++) {
            urgencia.procesarTodo();
            EstadoCamas estado = urgencia.repository.findEstadoCamas(Duration.ofSeconds(5));
            pausas.add(Duration.between(urgencia.reloj.instant(), estado.proximoIntento())
                    .toSeconds());
            urgencia.reloj.avanzar(Duration.between(urgencia.reloj.instant(), estado.proximoIntento())
                    .minusMillis(1));
            assertThat(urgencia.procesador().procesarSiguiente()).isFalse(); // un milisegundo antes, nada
            urgencia.reloj.avanzar(Duration.ofMillis(1));
        }
        urgencia.camas.levantar();
        urgencia.procesarTodo();

        assertThat(pausas).containsExactly(5L, 10L, 20L, 40L, 60L, 60L, 60L);
        assertThat(urgencia.solicitud("PAC-1").box()).isEqualTo("BOX-1");
        assertThat(urgencia.repository.findEstadoCamas(Duration.ofSeconds(5)))
                .isEqualTo(new EstadoCamas(Duration.ofSeconds(5), null, false));
    }

    @Test
    void lasPendientesRecibenBoxEnElOrdenVigenteDeLaColaSegunHayaBoxes() {
        urgencia = new UrgenciaConCamas(1);
        urgencia.enEspera("PAC-4", "08:00", 4);
        urgencia.enEspera("PAC-3", "11:00", 3);
        urgencia.pedir("PAC-3"); // a las 11:00 PAC-3 va antes que PAC-4
        urgencia.pedir("PAC-4");
        urgencia.camas.caer();
        urgencia.procesarTodo();

        urgencia.enEspera("PAC-9", "12:01", 5); // PAC-4 espera 241 min y sube a C3, delante de PAC-3
        urgencia.camas.levantar();
        urgencia.reloj.avanzar(Duration.ofSeconds(5));
        urgencia.procesarTodo();

        assertThat(urgencia.solicitud("PAC-4").box()).isEqualTo("BOX-1");
        assertThat(urgencia.solicitud("PAC-3").situacion()).isEqualTo(SituacionSolicitud.PENDIENTE);
        assertThat(urgencia.solicitud("PAC-3").motivo()).isEqualTo(MotivoPendiente.SIN_BOXES);
    }

    @Test
    void unaLiberacionPropiaReintentaDeInmediatoAQuienEsperaPorFaltaDeBoxes() {
        urgencia = new UrgenciaConCamas(1);
        urgencia.enEspera("PAC-1", "09:00", 2);
        urgencia.enEspera("PAC-2", "09:01", 3);
        urgencia.pedir("PAC-1");
        urgencia.procesarTodo();
        urgencia.pedir("PAC-2");
        urgencia.procesarTodo();
        assertThat(urgencia.solicitud("PAC-2").motivo()).isEqualTo(MotivoPendiente.SIN_BOXES);

        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        urgencia.evento("PAC-1", "alta", "10:00", null, null);
        urgencia.procesarTodo(); // sin avanzar el reloj: la pausa de 5 s no ha vencido

        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.LIBERADA);
        assertThat(urgencia.solicitud("PAC-2").box()).isEqualTo("BOX-1");
    }

    // ---- T28: liberaciones ----

    @Test
    void alEgresarSeLiberaElBoxAsignado() {
        asignado("PAC-1", "BOX-1");
        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        urgencia.evento("PAC-1", "alta", "10:00", null, null);

        urgencia.procesarTodo();

        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.LIBERADA);
        assertThat(urgencia.camas.boxPorClave()).isEmpty();
        assertThat(urgencia.repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::detalle)
                .endsWith("BOX-1 por liberar: la persona egresó", "BOX-1 liberado en camas");
    }

    @Test
    void unBoxDistintoDelAsignadoSeAdvierteYSeLibera() {
        asignado("PAC-1", "BOX-1");

        Registro registro = urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-3");
        urgencia.procesarTodo();

        assertThat(registro.advertencias()).containsExactly("BOX-3 es distinto del box asignado BOX-1");
        assertThat(urgencia.repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo, EntradaHistorial::detalle)
                .contains(tuple(TipoEntrada.ADVERTENCIA, "BOX-3 es distinto del box asignado BOX-1"));
        assertThat(urgencia.camas.boxPorClave()).isEmpty();
    }

    @Test
    void elMismoBoxDelAsignadoNoAdvierteNiLibera() {
        asignado("PAC-1", "BOX-1");

        Registro registro = urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        urgencia.procesarTodo();

        assertThat(registro.advertencias()).isEmpty();
        assertThat(urgencia.camas.boxPorClave()).hasSize(1);
    }

    @Test
    void respuestaPerdidaConElMismoBoxDeLaAtencionSeConserva() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.programar(ResultadoCamas.DEMORA); // camas asignó BOX-1, pero la respuesta no llegó
        urgencia.camas.despuesDeLlamar(() -> urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1"));
        urgencia.procesarTodo();
        urgencia.camas.despuesDeLlamar(() -> {});

        assertThat(urgencia.camas.llamadas()).endsWith("estado");
        SolicitudBox solicitud = urgencia.solicitud("PAC-1");
        assertThat(solicitud.box()).isEqualTo("BOX-1");
        assertThat(solicitud.liberacion()).isNull();

        urgencia.evento("PAC-1", "alta", "10:00", null, null);
        urgencia.procesarTodo();
        assertThat(urgencia.camas.boxPorClave()).isEmpty();
    }

    @Test
    void respuestaPerdidaConOtroBoxSeLiberaYSeAdvierte() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.programar(ResultadoCamas.DEMORA);
        urgencia.camas.despuesDeLlamar(() -> urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-5"));

        urgencia.procesarTodo();

        assertThat(urgencia.camas.boxPorClave()).isEmpty();
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.LIBERADA);
        assertThat(urgencia.repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo, EntradaHistorial::detalle)
                .contains(tuple(TipoEntrada.ADVERTENCIA, "BOX-5 es distinto del box asignado BOX-1"));
    }

    @Test
    void sinBoxEnCamasIgualSeLiberaLaClaveParaAnularla() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.camas.caer();
        urgencia.procesarTodo();
        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-2");
        urgencia.camas.levantar();
        urgencia.reloj.avanzar(Duration.ofSeconds(5));

        urgencia.procesarTodo();

        String clave = urgencia.solicitud("PAC-1").clave();
        assertThat(urgencia.camas.anuladas()).containsExactly(clave);
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.LIBERADA);
    }

    @Test
    void unaSolicitudNuncaIntentadaSeCancelaSinLlamarACamas() {
        urgencia.enEspera("PAC-1", "09:00", 3);
        urgencia.pedir("PAC-1");
        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-2");

        urgencia.procesarTodo();

        assertThat(urgencia.camas.llamadas()).isEmpty();
        assertThat(urgencia.solicitud("PAC-1").situacion()).isEqualTo(SituacionSolicitud.CANCELADA);
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isNull();
    }

    @Test
    void conCamasCaidoLaLiberacionSeReintentaDespuesDeLaPausa() {
        asignado("PAC-1", "BOX-1");
        urgencia.evento("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        urgencia.evento("PAC-1", "alta", "10:00", null, null);
        urgencia.camas.caer();

        urgencia.procesarTodo();
        assertThat(urgencia.camas.llamadas())
                .filteredOn(l -> l.startsWith("liberar"))
                .hasSize(3);
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.POR_LIBERAR);
        assertThat(urgencia.procesador().procesarSiguiente()).isFalse();

        urgencia.camas.levantar();
        urgencia.reloj.avanzar(Duration.ofSeconds(5));
        urgencia.procesarTodo();
        assertThat(urgencia.solicitud("PAC-1").liberacion()).isEqualTo(Liberacion.LIBERADA);
        assertThat(urgencia.camas.boxPorClave()).isEmpty();
    }

    private void asignado(String pacienteId, String box) {
        urgencia.enEspera(pacienteId, "09:00", 3);
        urgencia.pedir(pacienteId);
        urgencia.procesarTodo();
        assertThat(urgencia.solicitud(pacienteId).box()).isEqualTo(box);
    }
}
