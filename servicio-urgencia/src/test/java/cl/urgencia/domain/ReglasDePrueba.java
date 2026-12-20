package cl.urgencia.domain;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.infrastructure.reloj.RelojDeEventos;
import java.time.Duration;
import java.util.Map;

/** Los valores del enunciado y de la configuración, para las pruebas que no la leen. */
public final class ReglasDePrueba {

    public static final TiemposObjetivo TIEMPOS = new TiemposObjetivo(Map.of(
            Categoria.C1, Duration.ZERO,
            Categoria.C2, Duration.ofMinutes(10),
            Categoria.C3, Duration.ofMinutes(60),
            Categoria.C4, Duration.ofMinutes(120),
            Categoria.C5, Duration.ofMinutes(240)));

    public static final ReglaSaturacion SATURACION = new ReglaSaturacion(5, Duration.ofMinutes(60));

    public static final Duration MARGEN_FUTURO = Duration.ofHours(24);

    /** El reloj de la demo: avanza con los eventos. */
    public static RelojUrgenciaPort relojDeEventos(UrgenciaRepositoryPort repository) {
        return new RelojDeEventos(repository, MARGEN_FUTURO);
    }

    private ReglasDePrueba() {}
}
