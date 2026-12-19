package cl.urgencia.domain.model;

import java.time.Duration;
import java.util.Map;

/** Espera máxima deseada para cada categoría (FR7). */
public record TiemposObjetivo(Map<Categoria, Duration> porCategoria) {

    public TiemposObjetivo {
        for (Categoria categoria : Categoria.values()) {
            Duration tiempo = porCategoria.get(categoria);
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
