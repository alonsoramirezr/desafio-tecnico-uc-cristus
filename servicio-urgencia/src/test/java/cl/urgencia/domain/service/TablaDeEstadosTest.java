package cl.urgencia.domain.service;

import static cl.urgencia.domain.ReglasDePrueba.SATURACION;
import static cl.urgencia.domain.ReglasDePrueba.TIEMPOS;
import static cl.urgencia.domain.ReglasDePrueba.relojDeEventos;
import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Estado;
import cl.urgencia.domain.model.EventoRecibido;
import cl.urgencia.domain.model.Persona;
import cl.urgencia.domain.model.Registro;
import cl.urgencia.infrastructure.persistence.repositories.InMemoryUrgenciaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Las 25 combinaciones de estado y evento del plan del slice 2, y el orden de las horas (FR4, FR5 y FR28). */
class TablaDeEstadosTest {

    private static final String PACIENTE = "PAC-1";

    /** Los eventos que llevan a cada estado, uno por hora desde las 09:00. */
    private static final List<String> RECORRIDO = List.of("llegada", "triage", "inicio_atencion", "alta");

    private final InMemoryUrgenciaRepository repository = new InMemoryUrgenciaRepository();
    private final EventoServiceImpl service =
            new EventoServiceImpl(repository, TIEMPOS, SATURACION, relojDeEventos(repository));
    private int eventos;

    @ParameterizedTest
    @CsvSource({
        "SIN_REGISTRO, llegada, LLEGO",
        "LLEGO, triage, EN_ESPERA",
        "EN_ESPERA, inicio_atencion, EN_ATENCION",
        "EN_ATENCION, alta, EGRESADA",
        "EN_ATENCION, hospitalizacion, EGRESADA"
    })
    void aceptaLoQueSigueLaTabla(String desde, String tipo, Estado hasta) {
        llevarA(desde);

        assertThat(registrar(tipo, "15:00").registrado().aceptado()).isTrue();
        assertThat(persona()).get().extracting(Persona::estado).isEqualTo(hasta);
    }

    @ParameterizedTest
    @CsvSource({
        "LLEGO, llegada, LLEGADA_REPETIDA",
        "EN_ESPERA, llegada, LLEGADA_REPETIDA",
        "EN_ATENCION, llegada, LLEGADA_REPETIDA",
        "EGRESADA, llegada, LLEGADA_REPETIDA",
        "SIN_REGISTRO, triage, TRIAGE_SIN_LLEGADA",
        "EN_ESPERA, triage, TRIAGE_REPETIDO",
        "EN_ATENCION, triage, TRIAGE_REPETIDO",
        "EGRESADA, triage, TRIAGE_REPETIDO",
        "SIN_REGISTRO, inicio_atencion, INICIO_SIN_TRIAGE",
        "LLEGO, inicio_atencion, INICIO_SIN_TRIAGE",
        "EN_ATENCION, inicio_atencion, INICIO_REPETIDO",
        "EGRESADA, inicio_atencion, INICIO_REPETIDO",
        "SIN_REGISTRO, alta, EGRESO_SIN_ATENCION",
        "LLEGO, alta, EGRESO_SIN_ATENCION",
        "EN_ESPERA, alta, EGRESO_SIN_ATENCION",
        "EGRESADA, alta, EGRESO_REPETIDO",
        "SIN_REGISTRO, hospitalizacion, EGRESO_SIN_ATENCION",
        "LLEGO, hospitalizacion, EGRESO_SIN_ATENCION",
        "EN_ESPERA, hospitalizacion, EGRESO_SIN_ATENCION",
        "EGRESADA, hospitalizacion, EGRESO_REPETIDO"
    })
    void rechazaLoDemasSinCambiarNada(String desde, String tipo, String codigo) {
        llevarA(desde);
        Optional<Persona> antes = persona();
        Optional<Instant> horaAntes = repository.findUltimaHora();

        assertThat(codigo(registrar(tipo, "15:00"))).isEqualTo(codigo);
        assertThat(persona()).isEqualTo(antes);
        assertThat(repository.findUltimaHora()).isEqualTo(horaAntes);
    }

    @ParameterizedTest
    @CsvSource({
        "LLEGO, triage, 08:59, 09:00",
        "EN_ESPERA, inicio_atencion, 09:59, 10:00",
        "EN_ATENCION, alta, 10:59, 11:00",
        "EN_ATENCION, hospitalizacion, 10:59, 11:00"
    })
    void rechazaUnaHoraAnteriorYAceptaLaMisma(String desde, String tipo, String anterior, String misma) {
        llevarA(desde);
        Optional<Persona> antes = persona();

        assertThat(codigo(registrar(tipo, anterior))).isEqualTo("HORA_ANTERIOR");
        assertThat(persona()).isEqualTo(antes);
        assertThat(registrar(tipo, misma).registrado().aceptado()).isTrue();
    }

    @Test
    void siFallanElEstadoYLaHoraInformaElEstado() {
        llevarA("LLEGO");

        assertThat(codigo(registrar("alta", "08:00"))).isEqualTo("EGRESO_SIN_ATENCION");
    }

    @Test
    void laHoraSoloSeComparaConLaDeLaMismaPersona() {
        llevarA("EN_ATENCION");

        EventoRecibido deOtraPersona = new EventoRecibido("EV-9", "PAC-2", "llegada", hora("07:00"), null, null);

        assertThat(service.registrar(deOtraPersona).registrado().aceptado()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"alta", "hospitalizacion"})
    void quienIniciaSuAtencionSaleDeLaColaYNoVuelve(String egreso) {
        llevarA("EN_ESPERA");
        assertThat(repository.findEnEspera()).hasSize(1);

        registrar("inicio_atencion", "11:00");
        assertThat(repository.findEnEspera()).isEmpty();

        registrar(egreso, "12:00");
        assertThat(repository.findEnEspera()).isEmpty();
    }

    private void llevarA(String estado) {
        int eventos = estado.equals("SIN_REGISTRO") ? 0 : Estado.valueOf(estado).ordinal() + 1;
        for (int i = 0; i < eventos; i++) {
            registrar(RECORRIDO.get(i), "%02d:00".formatted(9 + i));
        }
    }

    private Registro registrar(String tipo, String hora) {
        return service.registrar(new EventoRecibido("EV-NUEVO-" + ++eventos, PACIENTE, tipo, hora(hora), 3, "BOX-1"));
    }

    private Optional<Persona> persona() {
        return repository.findPersona(PACIENTE);
    }

    private static String codigo(Registro registro) {
        return registro.registrado().codigo();
    }

    private static Instant hora(String hora) {
        return Instant.parse("2026-12-16T" + hora + ":00Z");
    }
}
