package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Result;
import cl.urgencia.infrastructure.persistence.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EventoServiceImplTest {

    private static final Instant HORA = Instant.parse("2026-12-16T09:00:00Z");

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final EventoServiceImpl service = new EventoServiceImpl(repository);

    @Test
    void quienLlegaQuedaRegistradoPeroNoEnEspera() {
        Result<Persona> result = llegada("PAC-1");

        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(repository.findPersona("PAC-1"))
                .get()
                .extracting(Persona::estado)
                .isEqualTo(Estado.LLEGO);
        assertThat(repository.findEnEspera()).isEmpty();
    }

    @Test
    void conElTriageEntraALaEspera() {
        llegada("PAC-1");

        Result<Persona> result = triage("PAC-1", 3);

        assertThat(result).isInstanceOf(Result.Success.class);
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

        assertThat(llegada("PAC-241"))
                .isEqualTo(Result.fail("PAC-241 ya tiene una llegada registrada", "LLEGADA_REPETIDA"));
        assertThat(repository.findPersona("PAC-241")).contains(antes);
    }

    @Test
    void rechazaUnTriageSinLlegadaYAceptaElPosterior() {
        assertThat(triage("PAC-242", 3))
                .isEqualTo(Result.fail("PAC-242 no tiene una llegada registrada", "TRIAGE_SIN_LLEGADA"));
        assertThat(repository.findPersona("PAC-242")).isEmpty();

        llegada("PAC-242");
        assertThat(triage("PAC-242", 5)).isInstanceOf(Result.Success.class);
    }

    @Test
    void rechazaUnSegundoTriageSinCambiarLaCategoria() {
        llegada("PAC-1");
        triage("PAC-1", 3);

        assertThat(errorCode(triage("PAC-1", 1))).isEqualTo("TRIAGE_REPETIDO");
        assertThat(repository.findPersona("PAC-1"))
                .get()
                .extracting(Persona::categoria)
                .isEqualTo(Categoria.C3);
    }

    @Test
    void rechazaUnEventoMalFormado() {
        llegada("PAC-1");

        assertThat(errorCode(triage("PAC-1", 9))).isEqualTo("CATEGORIA_INVALIDA");
        assertThat(repository.findEnEspera()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"inicio_atencion", "alta", "hospitalizacion"})
    void rechazaLosEventosQueTodaviaNoEstanDisponibles(String tipo) {
        llegada("PAC-1");
        triage("PAC-1", 3);

        Result<Persona> result = service.registrar("EV-3", "PAC-1", tipo, HORA, null, "BOX-1");

        assertThat(result).isEqualTo(Result.fail(tipo + " todavía no está disponible", "TIPO_NO_DISPONIBLE"));
        assertThat(repository.findEnEspera()).hasSize(1);
    }

    @Test
    void siLlegaElMismoEventoALaVezSoloSeAplicaUno() throws Exception {
        List<Callable<Result<Persona>>> llegadas = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String pacienteId = "PAC-" + i / 10; // 10 llegadas simultáneas de cada persona
            llegadas.add(() -> llegada(pacienteId));
        }

        int aceptadas = 0;
        try (ExecutorService executor = Executors.newFixedThreadPool(20)) {
            for (Future<Result<Persona>> future : executor.invokeAll(llegadas)) {
                if (future.get() instanceof Result.Success<Persona>) {
                    aceptadas++;
                }
            }
        }

        assertThat(aceptadas).isEqualTo(20);
    }

    private Result<Persona> llegada(String pacienteId) {
        return service.registrar("EV-1", pacienteId, "llegada", HORA, null, null);
    }

    private Result<Persona> triage(String pacienteId, int categoria) {
        return service.registrar("EV-2", pacienteId, "triage", HORA.plusSeconds(600), categoria, null);
    }

    private static String errorCode(Result<Persona> result) {
        return ((Result.Failure<Persona>) result).errorCode();
    }
}
