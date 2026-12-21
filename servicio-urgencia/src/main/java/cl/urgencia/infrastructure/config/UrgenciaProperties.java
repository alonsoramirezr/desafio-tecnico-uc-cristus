package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.Categoria;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("urgencia")
public record UrgenciaProperties(
        @DefaultValue Map<Categoria, Duration> tiemposObjetivo,
        @DefaultValue Saturacion saturacion,
        @DefaultValue Reloj reloj,
        @DefaultValue Camas camas) {

    public record Saturacion(int personas, Duration pausa) {}

    /** Qué reloj mide las esperas, y cuánto puede adelantarse un evento en cada caso (D38 y D39). */
    public record Reloj(
            @DefaultValue("eventos") ModoReloj modo,
            @DefaultValue("24h") Duration margenFuturoEventos,
            @DefaultValue("5m") Duration margenFuturoReal) {}

    /**
     * Cómo se llama a camas (FR14, D-4 y D64). En modo rápido, el tiempo máximo y todas las pausas se dividen por 10,
     * para la demo.
     */
    public record Camas(
            @DefaultValue("http://localhost:8081") URI url,
            @DefaultValue("3s") Duration tiempoMaximo,
            @DefaultValue("3") int intentos,
            @DefaultValue({"500ms", "1s"}) List<Duration> pausasEntreIntentos,
            @DefaultValue("5s") Duration pausaInicial,
            @DefaultValue("60s") Duration pausaMaxima,
            @DefaultValue("15s") Duration reserva,
            @DefaultValue("false") boolean rapido) {

        public Duration ajustada(Duration duracion) {
            return rapido ? duracion.dividedBy(10) : duracion;
        }
    }

    public enum ModoReloj {
        EVENTOS,
        REAL
    }
}
