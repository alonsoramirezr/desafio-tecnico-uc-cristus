package cl.urgencia.domain.model;

import static cl.urgencia.domain.ReglasDePrueba.SATURACION;
import static cl.urgencia.domain.ReglasDePrueba.TIEMPOS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReglaSaturacionTest {

    private static final Instant AHORA = Instant.parse("2026-12-16T12:00:00Z");

    @Test
    void con4PersonasEnC3NoHayAlerta() {
        assertThat(SATURACION.evaluar(cola(personas(4, Categoria.C3, 30)), Optional.empty()))
                .isEmpty();
    }

    @Test
    void con5PersonasEnC3HayAlertaEIndicaQuienesSon() {
        List<Persona> enEspera = personas(5, Categoria.C3, 30);
        enEspera.add(persona("PAC-C2", Categoria.C2, 30));
        enEspera.add(persona("PAC-C4", Categoria.C4, 30));

        assertThat(SATURACION.evaluar(cola(enEspera), Optional.empty()))
                .contains(new Alerta(
                        TipoAlerta.SATURACION,
                        AHORA,
                        "5 personas en espera en C3",
                        List.of("PAC-1", "PAC-2", "PAC-3", "PAC-4", "PAC-5")));
    }

    @Test
    void unaC4QueSubeAC3Cuenta() {
        List<Persona> enEspera = personas(4, Categoria.C3, 30);
        enEspera.add(persona("PAC-104", Categoria.C4, 241));

        Alerta alerta = SATURACION.evaluar(cola(enEspera), Optional.empty()).orElseThrow();

        // Va primero porque es quien más espera.
        assertThat(alerta.pacienteIds()).containsExactly("PAC-104", "PAC-1", "PAC-2", "PAC-3", "PAC-4");
    }

    @Test
    void unaC3QueSubeAC2NoCuenta() {
        List<Persona> enEspera = personas(4, Categoria.C3, 30);
        enEspera.add(persona("PAC-204", Categoria.C3, 121));

        assertThat(SATURACION.evaluar(cola(enEspera), Optional.empty())).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"59, false", "60, true"})
    void entreDosAlertasPasanAlMenos60Minutos(long minutos, boolean hayAlerta) {
        Cola cola = cola(personas(5, Categoria.C3, 30));

        assertThat(SATURACION.evaluar(cola, alertaHace(minutos)).isPresent()).isEqualTo(hayAlerta);
    }

    @Test
    void lasPersonasYLaPausaSonConfigurables() {
        ReglaSaturacion regla = new ReglaSaturacion(3, Duration.ofMinutes(30));
        Cola conTres = cola(personas(3, Categoria.C3, 30));

        assertThat(regla.evaluar(cola(personas(2, Categoria.C3, 30)), Optional.empty()))
                .isEmpty();
        assertThat(regla.evaluar(conTres, alertaHace(29))).isEmpty();
        assertThat(regla.evaluar(conTres, alertaHace(30))).isPresent();
    }

    @Test
    void rechazaValoresSinSentido() {
        assertThatThrownBy(() -> new ReglaSaturacion(0, Duration.ofMinutes(60)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReglaSaturacion(5, Duration.ofMinutes(-1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ReglaSaturacion(5, null)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Optional<Alerta> alertaHace(long minutos) {
        return Optional.of(Alerta.saturacion(AHORA.minus(Duration.ofMinutes(minutos)), List.of("PAC-9")));
    }

    private static Cola cola(List<Persona> enEspera) {
        return Cola.en(AHORA, enEspera, TIEMPOS);
    }

    private static List<Persona> personas(int cantidad, Categoria categoria, long esperaMin) {
        List<Persona> personas = new ArrayList<>();
        for (int i = 1; i <= cantidad; i++) {
            personas.add(persona("PAC-" + i, categoria, esperaMin - i)); // la primera es la que más espera
        }
        return personas;
    }

    private static Persona persona(String pacienteId, Categoria categoria, long esperaMin) {
        Instant triage = AHORA.minus(Duration.ofMinutes(esperaMin));
        return new Persona(pacienteId, Estado.EN_ESPERA, triage, categoria, triage, 1L, triage);
    }
}
