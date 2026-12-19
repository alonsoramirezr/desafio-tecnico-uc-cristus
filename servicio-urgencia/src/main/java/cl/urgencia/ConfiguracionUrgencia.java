package cl.urgencia;

import cl.urgencia.dominio.Categoria;
import cl.urgencia.dominio.TiemposObjetivo;
import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Entrega al dominio los valores de application.yaml, para que el dominio no dependa de Spring. */
@Configuration
@EnableConfigurationProperties(ConfiguracionUrgencia.Propiedades.class)
class ConfiguracionUrgencia {

    @ConfigurationProperties("urgencia")
    record Propiedades(@DefaultValue Map<Categoria, Duration> tiemposObjetivo) {}

    @Bean
    TiemposObjetivo tiemposObjetivo(Propiedades propiedades) {
        return new TiemposObjetivo(propiedades.tiemposObjetivo());
    }
}
