package cl.urgencia.domain;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import java.time.Duration;
import java.util.Map;

/** Los valores del enunciado, para las pruebas que no leen la configuración. */
public final class ReglasDePrueba {

    public static final TiemposObjetivo TIEMPOS = new TiemposObjetivo(Map.of(
            Categoria.C1, Duration.ZERO,
            Categoria.C2, Duration.ofMinutes(10),
            Categoria.C3, Duration.ofMinutes(60),
            Categoria.C4, Duration.ofMinutes(120),
            Categoria.C5, Duration.ofMinutes(240)));

    public static final ReglaSaturacion SATURACION = new ReglaSaturacion(5, Duration.ofMinutes(60));

    private ReglasDePrueba() {}
}
