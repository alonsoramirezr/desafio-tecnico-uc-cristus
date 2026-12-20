package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.AlertaUseCase;
import cl.urgencia.domain.ports.in.ColaUseCase;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.domain.service.AlertaServiceImpl;
import cl.urgencia.domain.service.ColaServiceImpl;
import cl.urgencia.domain.service.EventoServiceImpl;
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

    @Bean
    public ReglaSaturacion reglaSaturacion(UrgenciaProperties properties) {
        UrgenciaProperties.Saturacion saturacion = properties.saturacion();
        return new ReglaSaturacion(saturacion.personas(), saturacion.pausa());
    }

    @Bean
    public EventoUseCase eventoUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            ReglaSaturacion reglaSaturacion) {
        return new EventoServiceImpl(urgenciaRepositoryPort, tiemposObjetivo, reglaSaturacion);
    }

    @Bean
    public ColaUseCase colaUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort, TiemposObjetivo tiemposObjetivo) {
        return new ColaServiceImpl(urgenciaRepositoryPort, tiemposObjetivo);
    }

    @Bean
    public AlertaUseCase alertaUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        return new AlertaServiceImpl(urgenciaRepositoryPort);
    }
}
