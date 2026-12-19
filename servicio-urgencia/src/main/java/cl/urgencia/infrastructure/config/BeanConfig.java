package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.TiemposObjetivo;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Crea las piezas del dominio, para que el dominio no dependa de Spring. */
@Configuration
@EnableConfigurationProperties(UrgenciaProperties.class)
public class BeanConfig {

    @Bean
    public TiemposObjetivo tiemposObjetivo(UrgenciaProperties properties) {
        return new TiemposObjetivo(properties.tiemposObjetivo());
    }
}
