package cl.urgencia.domain.service;

import static cl.urgencia.domain.ReglasDePrueba.SATURACION;
import static cl.urgencia.domain.ReglasDePrueba.TIEMPOS;
import static cl.urgencia.domain.ReglasDePrueba.relojDeEventos;
import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Alerta;
import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.EventoRegistrado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.domain.model.TipoAlerta;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class EventoServiceImplTest {

    private static final Instant HORA = Instant.parse("2026-12-16T09:00:00Z");

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final EventoServiceImpl service =
            new EventoServiceImpl(repository, TIEMPOS, SATURACION, relojDeEventos(repository));
    private int eventos;

    @Test
    void quienLlegaQuedaRegistradoPeroNoEnEspera() {
        Registro registro = llegada("PAC-1");

        assertAceptado(registro);
        assertThat(repository.findPersona("PAC-1"))
                .get()
                .extracting(Persona::estado)
                .isEqualTo(Estado.LLEGO);
        assertThat(repository.findEnEspera()).isEmpty();
    }

    @Test
    void conElTriageEntraALaEspera() {
        llegada("PAC-1");

        Registro registro = triage("PAC-1", 3);

        assertAceptado(registro);
        assertThat(repository.findEnEspera()).extracting(Persona::pacienteId).containsExactly("PAC-1");
    }

    @Test
    void numeraLosTriagesSegunSeRegistran() {
        llegada("PAC-1");
        llegada("PAC-2");
        triage("PAC-2", 3);
        triage("PAC-1", 3);

        Long primero = repository.findPersona("PAC-2").orElseThrow().ordenTriage();
        Long segundo = repository.findPersona("PAC-1").orElseThrow().ordenTriage();
        assertThat(primero).isLessThan(segundo);
    }

    @Test
    void rechazaUnaSegundaLlegadaSinCambiarALaPersona() {
        llegada("PAC-241");
        triage("PAC-241", 2);
        Persona antes = repository.findPersona("PAC-241").orElseThrow();

        EventoRegistrado rechazo = llegada("PAC-241").registrado();
        assertThat(rechazo.motivo()).isEqualTo("PAC-241 ya tiene una llegada registrada");
        assertThat(rechazo.codigo()).isEqualTo("LLEGADA_REPETIDA");
        assertThat(repository.findPersona("PAC-241")).contains(antes);
    }

    @Test
    void rechazaUnTriageSinLlegadaYAceptaElPosterior() {
        assertThat(codigo(triage("PAC-242", 3))).isEqualTo("TRIAGE_SIN_LLEGADA");
        assertThat(repository.findPersona("PAC-242")).isEmpty();

        llegada("PAC-242");
        assertAceptado(triage("PAC-242", 5));
    }

    @Test
    void rechazaUnSegundoTriageSinCambiarLaCategoria() {
        llegada("PAC-1");
        triage("PAC-1", 3);

        assertThat(codigo(triage("PAC-1", 1))).isEqualTo("TRIAGE_REPETIDO");
        assertThat(repository.findPersona("PAC-1"))
                .get()
                .extracting(Persona::categoria)
                .isEqualTo(Categoria.C3);
    }

    @Test
    void rechazaUnEventoMalFormado() {
        llegada("PAC-1");

        assertThat(codigo(triage("PAC-1", 9))).isEqualTo("CATEGORIA_INVALIDA");
        assertThat(repository.findEnEspera()).isEmpty();
    }

    @Test
    void unRepetidoNoCambiaNada() {
        llegada("PAC-217");
        EventoRecibido triage = new EventoRecibido("EV-0037", "PAC-217", "triage", HORA.plusSeconds(600), 3, null);
        assertAceptado(service.registrar(triage));
        Persona antes = repository.findPersona("PAC-217").orElseThrow();

        Registro repetido = service.registrar(triage);

        assertThat(repetido.duplicado()).isTrue();
        assertThat(repetido.registrado().aceptado()).isTrue();
        assertThat(repository.findPersona("PAC-217")).contains(antes);
    }

    @Test
    void unRepetidoDeUnRechazoDevuelveElMotivoOriginalAunqueAhoraSeriaValido() {
        EventoRecibido triage = new EventoRecibido("EV-9004", "PAC-242", "triage", HORA.plusSeconds(600), 3, null);
        Registro original = service.registrar(triage);
        llegada("PAC-242");

        Registro repetido = service.registrar(triage);

        assertThat(original.duplicado()).isFalse();
        assertThat(repetido).isEqualTo(new Registro(original.registrado(), true, List.of()));
        assertThat(codigo(repetido)).isEqualTo("TRIAGE_SIN_LLEGADA");
        assertThat(repository.findEnEspera()).isEmpty();
    }

    @Test
    void rechazaUnEventIdReutilizadoConOtrosDatos() {
        llegada("PAC-217");
        service.registrar(new EventoRecibido("EV-0037", "PAC-217", "triage", HORA, 3, null));
        EventoRecibido otro = new EventoRecibido("EV-0037", "PAC-300", "llegada", HORA, null, null);

        Registro reutilizado = service.registrar(otro);

        assertThat(reutilizado.duplicado()).isFalse();
        assertThat(codigo(reutilizado)).isEqualTo("EVENT_ID_REUTILIZADO");
        assertThat(repository.findPersona("PAC-300")).isEmpty();
        assertThat(service.registrar(otro)).isEqualTo(new Registro(reutilizado.registrado(), true, List.of()));
    }

    @Test
    void losDatosInvalidosTambienSeReconocenAlRepetirse() {
        EventoRecibido sinPersona = new EventoRecibido("EV-1", null, "llegada", HORA, null, null);

        Registro original = service.rechazar(sinPersona, "paciente_id es obligatorio", "DATO_INVALIDO");
        Registro repetido = service.rechazar(sinPersona, "paciente_id es obligatorio", "DATO_INVALIDO");

        assertThat(codigo(original)).isEqualTo("DATO_INVALIDO");
        assertThat(original.duplicado()).isFalse();
        assertThat(repetido.duplicado()).isTrue();
    }

    @Test
    void sinEventIdNoSePuedeSaberSiEsUnRepetido() {
        EventoRecibido sinEventId = new EventoRecibido(null, "PAC-1", "llegada", HORA, null, null);

        service.rechazar(sinEventId, "event_id es obligatorio", "DATO_INVALIDO");

        assertThat(service.rechazar(sinEventId, "event_id es obligatorio", "DATO_INVALIDO")
                        .duplicado())
                .isFalse();
    }

    @Test
    void siLlegaElMismoEventoALaVezSoloSeAplicaUno() throws Exception {
        List<Callable<Registro>> llegadas = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            int persona = i / 10; // 10 copias simultáneas de cada llegada
            llegadas.add(() -> service.registrar(
                    new EventoRecibido("EV-" + persona, "PAC-" + persona, "llegada", HORA, null, null)));
        }

        int nuevas = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            for (Future<Registro> future : executor.invokeAll(llegadas)) {
                assertThat(future.get().registrado().aceptado()).isTrue();
                if (!future.get().duplicado()) {
                    nuevas++;
                }
            }
        }

        assertThat(nuevas).isEqualTo(20);
    }

    @Test
    void laQuintaPersonaEnC3EmiteUnaAlerta() {
        assertThat(dejar4EnEspera().alertas()).isEmpty();

        llegada("PAC-5");
        List<Alerta> alertas = triage("PAC-5", 3).alertas();

        assertThat(alertas)
                .containsExactly(
                        Alerta.saturacion(HORA.plusSeconds(600), List.of("PAC-1", "PAC-2", "PAC-3", "PAC-4", "PAC-5")));
        assertThat(repository.findAlertas()).isEqualTo(alertas);
    }

    @Test
    void conLaSalaSaturadaNoRepiteLaAlertaHastaLos60Minutos() {
        dejar4EnEspera();
        llegada("PAC-5");
        triage("PAC-5", 3); // 09:10

        assertThat(llegadaA("PAC-6", HORA.plusSeconds(69 * 60)).alertas()).isEmpty();
        assertThat(llegadaA("PAC-7", HORA.plusSeconds(70 * 60)).alertas()).hasSize(1);
        assertThat(repository.findUltimaAlerta(TipoAlerta.SATURACION))
                .map(Alerta::hora)
                .contains(HORA.plusSeconds(70 * 60));
    }

    @Test
    void unEventoAtrasadoNoRetrocedeLaHoraDeLaAlerta() {
        dejar4EnEspera();
        llegada("PAC-5");
        llegadaA("PAC-6", HORA.plusSeconds(30 * 60));

        assertThat(triage("PAC-5", 3).alertas()) // triage de las 09:10, cuando ya son las 09:30
                .extracting(Alerta::hora)
                .containsExactly(HORA.plusSeconds(30 * 60));
    }

    @Test
    void unRechazoOUnRepetidoNoEvaluanLaSaturacion() {
        dejar4EnEspera();
        llegada("PAC-5");
        EventoRecibido quinto = new EventoRecibido("EV-5", "PAC-5", "triage", HORA.plusSeconds(600), 3, null);
        assertThat(service.registrar(quinto).alertas()).hasSize(1);
        // Termina la pausa sin evaluar: si el rechazo o el repetido evaluaran, emitirían otra.
        repository.saveUltimaHora(HORA.plusSeconds(90 * 60));

        assertThat(service.registrar(quinto).alertas()).isEmpty();
        assertThat(triage("PAC-5", 3).alertas()).isEmpty();
        assertThat(repository.findAlertas()).hasSize(1);
    }

    /** Todas en C3. Devuelve el registro del último triage. */
    private Registro dejar4EnEspera() {
        Registro ultimo = null;
        for (int i = 1; i <= 4; i++) {
            llegada("PAC-" + i);
            ultimo = triage("PAC-" + i, 3);
        }
        return ultimo;
    }

    private Registro llegadaA(String pacienteId, Instant hora) {
        return service.registrar(new EventoRecibido(nuevoEventId(), pacienteId, "llegada", hora, null, null));
    }

    private Registro llegada(String pacienteId) {
        return service.registrar(new EventoRecibido(nuevoEventId(), pacienteId, "llegada", HORA, null, null));
    }

    private Registro triage(String pacienteId, int categoria) {
        return service.registrar(
                new EventoRecibido(nuevoEventId(), pacienteId, "triage", HORA.plusSeconds(600), categoria, null));
    }

    private String nuevoEventId() {
        return "EV-NUEVO-" + ++eventos;
    }

    private static void assertAceptado(Registro registro) {
        assertThat(registro.duplicado()).isFalse();
        assertThat(registro.registrado().aceptado()).isTrue();
    }

    private static String codigo(Registro registro) {
        return registro.registrado().codigo();
    }
}
