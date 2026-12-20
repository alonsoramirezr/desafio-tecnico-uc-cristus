package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.AlertaUseCase;
import cl.urgencia.domain.ports.in.AvisoUseCase;
import cl.urgencia.domain.ports.in.ColaUseCase;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.in.PersonaUseCase;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.domain.service.AlertaServiceImpl;
import cl.urgencia.domain.service.AvisoServiceImpl;
import cl.urgencia.domain.service.ColaServiceImpl;
import cl.urgencia.domain.service.EventoServiceImpl;
import cl.urgencia.domain.service.PersonaServiceImpl;
import cl.urgencia.domain.service.RevisionServiceImpl;
import cl.urgencia.infrastructure.reloj.RelojDeEventos;
import cl.urgencia.infrastructure.reloj.RelojReal;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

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

    /** La hora real. Las pruebas la reemplazan por una que controlan. */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public RelojUrgenciaPort relojUrgencia(
            UrgenciaProperties properties, UrgenciaRepositoryPort urgenciaRepositoryPort, Clock clock) {
        UrgenciaProperties.Reloj reloj = properties.reloj();
        return switch (reloj.modo()) {
            case EVENTOS -> new RelojDeEventos(urgenciaRepositoryPort, reloj.margenFuturoEventos());
            case REAL -> new RelojReal(clock, reloj.margenFuturoReal());
        };
    }

    @Bean
    public EventoUseCase eventoUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            ReglaSaturacion reglaSaturacion,
            RelojUrgenciaPort relojUrgencia,
            PlatformTransactionManager transactionManager) {
        EventoServiceImpl service =
                new EventoServiceImpl(urgenciaRepositoryPort, tiemposObjetivo, reglaSaturacion, relojUrgencia);
        return new EventoUseCaseTransaccional(service, new TransactionTemplate(transactionManager));
    }

    @Bean
    public RevisionUseCase revisionUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            RelojUrgenciaPort relojUrgencia,
            PlatformTransactionManager transactionManager) {
        RevisionServiceImpl service = new RevisionServiceImpl(urgenciaRepositoryPort, tiemposObjetivo, relojUrgencia);
        return new RevisionUseCaseTransaccional(service, new TransactionTemplate(transactionManager));
    }

    @Bean
    public ColaUseCase colaUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TiemposObjetivo tiemposObjetivo,
            RelojUrgenciaPort relojUrgencia) {
        return new ColaServiceImpl(urgenciaRepositoryPort, tiemposObjetivo, relojUrgencia);
    }

    @Bean
    public AlertaUseCase alertaUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        return new AlertaServiceImpl(urgenciaRepositoryPort);
    }

    @Bean
    public PersonaUseCase personaUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        return new PersonaServiceImpl(urgenciaRepositoryPort);
    }

    @Bean
    public AvisoUseCase avisoUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        return new AvisoServiceImpl(urgenciaRepositoryPort);
    }
}
