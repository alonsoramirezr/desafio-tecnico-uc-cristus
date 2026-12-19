package cl.urgencia.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TiemposObjetivoTest {

    @Test
    void entregaElTiempoDeCadaCategoria() {
        var tiempos = new TiemposObjetivo(tiemposValidos());

        assertThat(tiempos.de(Categoria.C1)).isEqualTo(Duration.ZERO);
        assertThat(tiempos.de(Categoria.C3)).isEqualTo(Duration.ofMinutes(60));
    }

    @Test
    void exigeUnTiempoParaCadaCategoria() {
        var incompletos = tiemposValidos();
        incompletos.remove(Categoria.C4);

        assertThatThrownBy(() -> new TiemposObjetivo(incompletos))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("C4");
    }

    @Test
    void noAceptaTiemposNegativos() {
        var negativos = tiemposValidos();
        negativos.put(Categoria.C2, Duration.ofMinutes(-1));

        assertThatThrownBy(() -> new TiemposObjetivo(negativos))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("C2");
    }

    @Test
    void noCambiaAunqueCambieElMapaOriginal() {
        var original = tiemposValidos();
        var tiempos = new TiemposObjetivo(original);

        original.put(Categoria.C3, Duration.ofMinutes(5));

        assertThat(tiempos.de(Categoria.C3)).isEqualTo(Duration.ofMinutes(60));
    }

    private static Map<Categoria, Duration> tiemposValidos() {
        return new EnumMap<>(Map.of(
                Categoria.C1, Duration.ZERO,
                Categoria.C2, Duration.ofMinutes(10),
                Categoria.C3, Duration.ofMinutes(60),
                Categoria.C4, Duration.ofMinutes(120),
                Categoria.C5, Duration.ofMinutes(240)));
    }
}
