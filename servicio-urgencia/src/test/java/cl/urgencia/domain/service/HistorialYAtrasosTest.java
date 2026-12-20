package cl.urgencia.domain.service;

import static cl.urgencia.domain.ReglasDePrueba.SATURACION;
import static cl.urgencia.domain.ReglasDePrueba.TIEMPOS;
import static cl.urgencia.domain.ReglasDePrueba.relojDeEventos;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import cl.urgencia.domain.RelojFijo;
import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Aviso;
import cl.urgencia.domain.model.AvisoEmitido;
import cl.urgencia.domain.model.EntradaHistorial;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.domain.model.TipoEntrada;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Historial (FR26), box ocupado (FR6), tiempo excedido (FR12), revisión (D7) y eventos en el futuro (D38). */
class HistorialYAtrasosTest {

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final EventoServiceImpl service =
            new EventoServiceImpl(repository, TIEMPOS, SATURACION, relojDeEventos(repository));
    private int eventos;

    @Test
    void cadaCambioYCadaRechazoQuedanEnElHistorialDeLaPersona() {
        enviar("PAC-1", "llegada", "09:00", null, null);
        enviar("PAC-1", "triage", "09:05", 3, null);
        enviar("PAC-1", "triage", "09:06", 3, null);
        enviar("PAC-1", "inicio_atencion", "09:30", null, "BOX-1");
        enviar("PAC-1", "alta", "10:00", null, null);

        assertThat(repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo, EntradaHistorial::detalle)
                .containsExactly(
                        tuple(TipoEntrada.CAMBIO_ESTADO, "llegada: LLEGO"),
                        tuple(TipoEntrada.CAMBIO_ESTADO, "triage C3: EN_ESPERA"),
                        tuple(TipoEntrada.RECHAZO, "TRIAGE_REPETIDO: PAC-1 ya tiene un triage registrado"),
                        tuple(TipoEntrada.CAMBIO_ESTADO, "inicio_atencion en BOX-1: EN_ATENCION"),
                        tuple(TipoEntrada.CAMBIO_ESTADO, "alta: EGRESADA"));
        assertThat(repository.findHistorial("PAC-1").getFirst().hora()).isEqualTo(hora("09:00"));
        assertThat(repository.findHistorial("PAC-1").getFirst().eventId()).isEqualTo("EV-1");
    }

    @Test
    void unBoxOcupadoSeAceptaConAdvertenciaYSeLiberaAlEgresar() {
        enAtencion("PAC-1", "BOX-2", "09:00");
        enviar("PAC-2", "llegada", "09:01", null, null);
        enviar("PAC-2", "triage", "09:02", 3, null);

        Registro ocupado = enviar("PAC-2", "inicio_atencion", "09:10", null, "BOX-2");

        assertThat(ocupado.registrado().aceptado()).isTrue();
        assertThat(ocupado.advertencias()).containsExactly("BOX-2 está ocupado por PAC-1");
        assertThat(repository.findHistorial("PAC-2"))
                .extracting(EntradaHistorial::tipo)
                .endsWith(TipoEntrada.CAMBIO_ESTADO, TipoEntrada.ADVERTENCIA);

        enviar("PAC-1", "alta", "09:20", null, null);
        enviar("PAC-2", "alta", "09:21", null, null);
        enviar("PAC-3", "llegada", "09:22", null, null);
        enviar("PAC-3", "triage", "09:23", 3, null);
        assertThat(enviar("PAC-3", "inicio_atencion", "09:30", null, "BOX-2").advertencias())
                .isEmpty();
    }

    @Test
    void elTiempoExcedidoSeAvisaUnaVezPorPersonaDesdeElMinutoSiguienteAlObjetivo() {
        enviar("PAC-1", "llegada", "09:00", null, null);
        enviar("PAC-1", "triage", "09:00", 3, null);

        assertThat(enviar("PAC-9", "llegada", "10:00", null, null).alertas()).isEmpty(); // 60 min: justo el objetivo
        List<Alerta> alertas = enviar("PAC-8", "llegada", "10:01", null, null).alertas();
        assertThat(enviar("PAC-7", "llegada", "10:30", null, null).alertas()).isEmpty();

        assertThat(alertas)
                .containsExactly(new Alerta(
                        TipoAlerta.TIEMPO_EXCEDIDO,
                        hora("10:01"),
                        "PAC-1 espera 61 min > objetivo 60 min de C3",
                        List.of("PAC-1")));
        assertThat(repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo)
                .containsOnlyOnce(TipoEntrada.ALERTA);
    }

    @Test
    void cadaAlertaQuedaComoAvisoEnElOrdenEnQueSeEmitio() {
        for (int i = 1; i <= 5; i++) {
            enviar("PAC-" + i, "llegada", "09:0" + i, null, null);
            enviar("PAC-" + i, "triage", "09:0" + i, 3, null);
        }
        List<Alerta> alertas = new ArrayList<>(repository.findAlertas());
        alertas.addAll(enviar("PAC-9", "llegada", "10:02", null, null).alertas());

        assertThat(repository.findAvisosDespuesDe(0))
                .extracting(AvisoEmitido::aviso)
                .containsExactlyElementsOf(alertas.stream().map(Aviso::de).toList());
        assertThat(repository.findAvisosDespuesDe(0))
                .extracting(AvisoEmitido::id)
                .startsWith(1L, 2L);
        assertThat(repository.findAvisosDespuesDe(0).getFirst().aviso().tipo()).isEqualTo("SATURACION");
        assertThat(repository.findAvisosDespuesDe(1)).hasSize(alertas.size() - 1);
    }

    @Test
    void elEscalamientoQuedaEnElHistorialUnaSolaVez() {
        enviar("PAC-104", "llegada", "06:55", null, null);
        enviar("PAC-104", "triage", "07:00", 4, null);

        enviar("PAC-9", "llegada", "11:00", null, null); // 240 min: todavía no escala
        enviar("PAC-8", "llegada", "11:01", null, null);
        enviar("PAC-7", "llegada", "11:05", null, null);

        assertThat(repository.findHistorial("PAC-104"))
                .filteredOn(entrada -> entrada.tipo() == TipoEntrada.ESCALAMIENTO)
                .extracting(EntradaHistorial::detalle, EntradaHistorial::hora)
                .containsExactly(tuple("escalada de C4 a C3: espera 241 min > 2 x 120 min", hora("11:01")));
    }

    @Test
    void sinEventosNuevosLaRevisionDetectaAtrasosYEscalamientos() {
        RelojFijo reloj = new RelojFijo(hora("09:00"));
        EventoServiceImpl conRelojReal = new EventoServiceImpl(repository, TIEMPOS, SATURACION, reloj);
        RevisionServiceImpl revision = new RevisionServiceImpl(repository, TIEMPOS, reloj);
        conRelojReal.registrar(evento("PAC-1", "llegada", "09:00", null, null));
        conRelojReal.registrar(evento("PAC-1", "triage", "09:00", 3, null));

        reloj.poner(hora("10:00"));
        assertThat(revision.revisar()).isEmpty();
        reloj.poner(hora("10:01"));
        assertThat(revision.revisar()).extracting(Alerta::tipo).containsExactly(TipoAlerta.TIEMPO_EXCEDIDO);
        reloj.poner(hora("11:01"));
        assertThat(revision.revisar()).isEmpty();

        assertThat(repository.findHistorial("PAC-1"))
                .extracting(EntradaHistorial::tipo)
                .containsOnlyOnce(TipoEntrada.ESCALAMIENTO, TipoEntrada.ALERTA);
    }

    @Test
    void sinEventosElRelojDeEventosNoTieneHoraYLaRevisionNoHaceNada() {
        assertThat(new RevisionServiceImpl(repository, TIEMPOS, relojDeEventos(repository)).revisar())
                .isEmpty();
    }

    @Test
    void conElRelojDeEventosSeRechazaUnEventoMasDe24HorasDespuesDelUltimo() {
        assertThat(enviar("PAC-1", "llegada", "2062-01-01T09:00").registrado().aceptado())
                .as("el primero no tiene con qué compararse")
                .isTrue();
        repository.saveUltimaHora(hora("09:00"));

        assertThat(enviar("PAC-2", "llegada", "2026-12-17T09:00").registrado().aceptado())
                .isTrue();
        Registro futuro = enviar("PAC-3", "llegada", "2026-12-18T09:01");

        assertThat(futuro.registrado().codigo()).isEqualTo("FECHA_HORA_FUTURA");
        assertThat(repository.findPersona("PAC-3")).isEmpty();
        assertThat(repository.findUltimaHora()).contains(Instant.parse("2026-12-17T12:00:00Z"));
    }

    private void enAtencion(String pacienteId, String box, String hora) {
        enviar(pacienteId, "llegada", hora, null, null);
        enviar(pacienteId, "triage", hora, 3, null);
        enviar(pacienteId, "inicio_atencion", hora, null, box);
    }

    private Registro enviar(String pacienteId, String tipo, String hora, Integer categoria, String box) {
        return service.registrar(evento(pacienteId, tipo, hora, categoria, box));
    }

    private Registro enviar(String pacienteId, String tipo, String fechaHora) {
        return service.registrar(new EventoRecibido(
                "EV-" + ++eventos, pacienteId, tipo, Instant.parse(fechaHora + ":00-03:00"), null, null));
    }

    private EventoRecibido evento(String pacienteId, String tipo, String hora, Integer categoria, String box) {
        return new EventoRecibido("EV-" + ++eventos, pacienteId, tipo, hora(hora), categoria, box);
    }

    private static Instant hora(String hora) {
        return Instant.parse("2026-12-16T" + hora + ":00-03:00");
    }
}
