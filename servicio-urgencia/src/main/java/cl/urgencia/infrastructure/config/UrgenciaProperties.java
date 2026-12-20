package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.Categoria;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("urgencia")
public record UrgenciaProperties(
        @DefaultValue Map<Categoria, Duration> tiemposObjetivo,
        @DefaultValue Saturacion saturacion) {

    public record Saturacion(int personas, Duration pausa) {}
}
