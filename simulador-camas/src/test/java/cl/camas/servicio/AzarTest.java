package cl.camas.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** Demoras y fallas del simulador (FR23, FR24, D47 y D49). */
class AzarTest {

    private static final Duration SEIS_SEGUNDOS = Duration.ofSeconds(6);

    @Test
    void laMismaSemillaRepiteLaSecuencia() {
        assertThat(llamadas(new Azar(42L, List.of(), SEIS_SEGUNDOS, 0.2, false), 50))
                .isEqualTo(llamadas(new Azar(42L, List.of(), SEIS_SEGUNDOS, 0.2, false), 50));
        assertThat(llamadas(new Azar(42L, List.of(), SEIS_SEGUNDOS, 0.2, false), 50))
                .isNotEqualTo(llamadas(new Azar(7L, List.of(), SEIS_SEGUNDOS, 0.2, false), 50));
    }

    @Test
    void fallaCercaDeUnaDeCadaCincoYDemoraEntreCeroYSeisSegundos() {
        List<Llamada> llamadas = llamadas(new Azar(1L, List.of(), SEIS_SEGUNDOS, 0.2, false), 10_000);

        assertThat(llamadas.stream().filter(Llamada::falla).count()).isBetween(1_850L, 2_150L);
        assertThat(llamadas)
                .allSatisfy(llamada -> assertThat(llamada.demora()).isBetween(Duration.ZERO, SEIS_SEGUNDOS));
        assertThat(llamadas.stream()
                        .mapToLong(llamada -> llamada.demora().toMillis())
                        .max()
                        .orElseThrow())
                .isGreaterThan(5_900);
    }

    @Test
    void primeroSigueLaSecuenciaFijaYDespuesElAzar() {
        Azar azar = new Azar(
                1L, List.of(PasoSecuencia.FALLA, PasoSecuencia.FALLA, PasoSecuencia.EXITO), SEIS_SEGUNDOS, 1.0, false);

        assertThat(llamadas(azar, 4))
                .containsExactly(
                        new Llamada(Duration.ZERO, true),
                        new Llamada(Duration.ZERO, true),
                        new Llamada(Duration.ZERO, false),
                        new Llamada(
                                llamadas(new Azar(1L, List.of(), SEIS_SEGUNDOS, 1.0, false), 1)
                                        .getFirst()
                                        .demora(),
                                true));
    }

    @Test
    void unPasoLentoDemoraElMaximoYResponde() {
        Azar azar = new Azar(1L, List.of(PasoSecuencia.LENTA), SEIS_SEGUNDOS, 0.2, false);

        assertThat(azar.siguiente()).isEqualTo(new Llamada(SEIS_SEGUNDOS, false));
    }

    @Test
    void elModoRapidoDivideLasEsperasPorDiez() {
        Azar normal = new Azar(3L, List.of(PasoSecuencia.LENTA), SEIS_SEGUNDOS, 0.2, false);
        Azar rapido = new Azar(3L, List.of(PasoSecuencia.LENTA), SEIS_SEGUNDOS, 0.2, true);

        for (int i = 0; i < 20; i++) {
            Llamada lenta = normal.siguiente();
            Llamada rapida = rapido.siguiente();
            assertThat(rapida.demora()).isEqualTo(lenta.demora().dividedBy(10));
            assertThat(rapida.falla()).isEqualTo(lenta.falla());
        }
    }

    private static List<Llamada> llamadas(Azar azar, int cantidad) {
        return IntStream.range(0, cantidad).mapToObj(i -> azar.siguiente()).toList();
    }
}
