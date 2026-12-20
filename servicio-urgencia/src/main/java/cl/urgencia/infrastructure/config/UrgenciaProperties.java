package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.Categoria;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("urgencia")
public record UrgenciaProperties(
        @DefaultValue Map<Categoria, Duration> tiemposObjetivo,
        @DefaultValue Saturacion saturacion,
        @DefaultValue Reloj reloj) {

    public record Saturacion(int personas, Duration pausa) {}

    /** Qué reloj mide las esperas, y cuánto puede adelantarse un evento en cada caso (D38 y D39). */
    public record Reloj(
            @DefaultValue("eventos") ModoReloj modo,
            @DefaultValue("24h") Duration margenFuturoEventos,
            @DefaultValue("5m") Duration margenFuturoReal) {}

    public enum ModoReloj {
        EVENTOS,
        REAL
    }
}
