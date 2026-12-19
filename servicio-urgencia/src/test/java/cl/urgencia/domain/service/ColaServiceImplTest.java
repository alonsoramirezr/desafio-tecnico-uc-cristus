package cl.urgencia.domain.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.delegatesTo;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.Cola;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.PersonaEnCola;
import cl.urgencia.domain.model.Result;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.infrastructure.persistence.InMemoryUrgenciaRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ColaServiceImplTest {

    private static final TiemposObjetivo TIEMPOS = new TiemposObjetivo(Map.of(
            Categoria.C1, Duration.ZERO,
            Categoria.C2, Duration.ofMinutes(10),
            Categoria.C3, Duration.ofMinutes(60),
            Categoria.C4, Duration.ofMinutes(120),
            Categoria.C5, Duration.ofMinutes(240)));

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final EventoServiceImpl eventoService = new EventoServiceImpl(repository);
    private final ColaServiceImpl service = new ColaServiceImpl(repository, TIEMPOS);

    @Test
    void sinEventosNiInstanteLaColaEstaVacia() {
        assertThat(service.consultar(null)).isEqualTo(Result.ok(new Cola(null, List.of())));
    }

    @Test
    void sinEventosSePuedeConsultarCualquierInstante() {
        assertThat(service.consultar(hora("11:05"))).isEqualTo(Result.ok(new Cola(hora("11:05"), List.of())));
    }

    @Test
    void sinInstanteUsaLaHoraDelUltimoEventoAceptado() {
        llegada("PAC-1", "09:00");
        triage("PAC-1", "09:10");
        llegada("PAC-2", "09:40");

        Cola cola = cola(null);

        assertThat(cola.instante()).isEqualTo(hora("09:40"));
        assertThat(cola.personas()).extracting(PersonaEnCola::esperaMin).containsExactly(30L);
    }

    @Test
    void unEventoAtrasadoNoHaceRetrocederLaUltimaHora() {
        llegada("PAC-1", "09:40");
        llegada("PAC-2", "09:00");

        assertThat(cola(null).instante()).isEqualTo(hora("09:40"));
    }

    @Test
    void unEventoRechazadoNoCambiaLaUltimaHora() {
        llegada("PAC-1", "09:00");
        triage("PAC-2", "10:00"); // no tiene llegada

        assertThat(cola(null).instante()).isEqualTo(hora("09:00"));
    }

    @Test
    void rechazaUnInstanteAnteriorAlUltimoEventoAceptado() {
        llegada("PAC-1", "09:00");

        assertThat(service.consultar(hora("08:59")))
                .isEqualTo(Result.fail(
                        "el instante es anterior al último evento aceptado", "INSTANTE_ANTERIOR_AL_ULTIMO_EVENTO"));
        assertThat(service.consultar(hora("09:00"))).isInstanceOf(Result.Success.class);
    }

    @Test
    void consultarNoCambiaLaUltimaHora() {
        llegada("PAC-1", "09:00");
        cola(hora("12:00"));

        assertThat(cola(null).instante()).isEqualTo(hora("09:00"));
    }

    @Test
    void siEntraUnTriageDuranteLaConsultaLaEsperaNoEsNegativa() {
        llegada("PAC-1", "09:00");
        UrgenciaRepositoryPort conTriageAlLeer = mock(UrgenciaRepositoryPort.class, delegatesTo(repository));
        doAnswer(invocation -> {
                    triage("PAC-1", "09:10");
                    return repository.findEnEspera();
                })
                .when(conTriageAlLeer)
                .findEnEspera();

        Result<Cola> result = new ColaServiceImpl(conTriageAlLeer, TIEMPOS).consultar(null);

        assertThat(((Result.Success<Cola>) result).value().personas())
                .extracting(PersonaEnCola::esperaMin)
                .containsExactly(0L);
    }

    @Test
    void siSeConsultaMientrasSeGuardaUnTriageLaEsperaNoEsNegativa() {
        llegada("PAC-1", "09:00");
        List<Cola> consultadas = new ArrayList<>();
        UrgenciaRepositoryPort conConsultaAlGuardar = mock(UrgenciaRepositoryPort.class, delegatesTo(repository));
        doAnswer(invocation -> {
                    repository.save(invocation.getArgument(0));
                    consultadas.add(cola(null));
                    return null;
                })
                .when(conConsultaAlGuardar)
                .save(any());

        new EventoServiceImpl(conConsultaAlGuardar)
                .registrar(new EventoRecibido("EV-2", "PAC-1", "triage", hora("09:10"), 3, null));

        assertThat(consultadas).hasSize(1);
        assertThat(consultadas.getFirst().personas())
                .extracting(PersonaEnCola::esperaMin)
                .containsExactly(0L);
    }

    private Cola cola(Instant instante) {
        return ((Result.Success<Cola>) service.consultar(instante)).value();
    }

    private void llegada(String pacienteId, String hora) {
        eventoService.registrar(
                new EventoRecibido("EV-L-" + pacienteId, pacienteId, "llegada", hora(hora), null, null));
    }

    private void triage(String pacienteId, String hora) {
        eventoService.registrar(new EventoRecibido("EV-T-" + pacienteId, pacienteId, "triage", hora(hora), 3, null));
    }

    private static Instant hora(String hora) {
        return Instant.parse("2026-12-16T" + hora + ":00Z");
    }
}
