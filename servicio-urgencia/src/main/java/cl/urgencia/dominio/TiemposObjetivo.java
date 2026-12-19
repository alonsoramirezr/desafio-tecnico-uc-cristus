package cl.urgencia.dominio;

import java.time.Duration;
import java.util.Map;

/** Espera máxima deseada para cada categoría (FR7). */
public record TiemposObjetivo(Map<Categoria, Duration> porCategoria) {

    public TiemposObjetivo {
        for (var categoria : Categoria.values()) {
            var tiempo = porCategoria.get(categoria);
            if (tiempo == null || tiempo.isNegative()) {
                throw new IllegalArgumentException("Tiempo objetivo ausente o negativo para " + categoria);
            }
        }
        porCategoria = Map.copyOf(porCategoria);
    }

    public Duration de(Categoria categoria) {
        return porCategoria.get(categoria);
    }
}
