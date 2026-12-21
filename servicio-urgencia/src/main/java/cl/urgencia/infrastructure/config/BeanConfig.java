package cl.urgencia.infrastructure.config;

import cl.urgencia.domain.model.PoliticaCamas;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.domain.ports.in.AlertaUseCase;
import cl.urgencia.domain.ports.in.AvisoUseCase;
import cl.urgencia.domain.ports.in.ColaUseCase;
import cl.urgencia.domain.ports.in.EventoUseCase;
import cl.urgencia.domain.ports.in.MetricasUseCase;
import cl.urgencia.domain.ports.in.PersonaUseCase;
import cl.urgencia.domain.ports.in.ProcesadorUseCase;
import cl.urgencia.domain.ports.in.RevisionUseCase;
import cl.urgencia.domain.ports.in.SolicitudUseCase;
import cl.urgencia.domain.ports.out.CamasPort;
import cl.urgencia.domain.ports.out.EsperaPort;
import cl.urgencia.domain.ports.out.RelojUrgenciaPort;
import cl.urgencia.domain.ports.out.TransaccionPort;
import cl.urgencia.domain.ports.out.UrgenciaRepositoryPort;
import cl.urgencia.domain.service.AlertaServiceImpl;
import cl.urgencia.domain.service.AvisoServiceImpl;
import cl.urgencia.domain.service.ColaServiceImpl;
import cl.urgencia.domain.service.EventoServiceImpl;
import cl.urgencia.domain.service.MetricasServiceImpl;
import cl.urgencia.domain.service.PersonaServiceImpl;
import cl.urgencia.domain.service.ProcesadorSolicitudes;
import cl.urgencia.domain.service.RevisionServiceImpl;
import cl.urgencia.domain.service.SolicitudServiceImpl;
import cl.urgencia.infrastructure.camas.CamasHttp;
import cl.urgencia.infrastructure.camas.EsperaReal;
import cl.urgencia.infrastructure.reloj.RelojDeEventos;
import cl.urgencia.infrastructure.reloj.RelojReal;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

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

    /** Los tiempos de la configuración, divididos por 10 en modo rápido (D64). */
    @Bean
    public PoliticaCamas politicaCamas(UrgenciaProperties properties) {
        UrgenciaProperties.Camas camas = properties.camas();
        List<Duration> pausas =
                camas.pausasEntreIntentos().stream().map(camas::ajustada).toList();
        return new PoliticaCamas(
                camas.intentos(),
                pausas,
                camas.ajustada(camas.pausaInicial()),
                camas.ajustada(camas.pausaMaxima()),
                camas.ajustada(camas.reserva()));
    }

    @Bean
    public CamasPort camasPort(UrgenciaProperties properties) {
        UrgenciaProperties.Camas camas = properties.camas();
        return new CamasHttp(new JsonMapper(), camas.url(), camas.ajustada(camas.tiempoMaximo()));
    }

    /** Las pruebas la reemplazan para simular horas sin esperarlas. */
    @Bean
    public EsperaPort esperaPort() {
        return new EsperaReal();
    }

    @Bean
    public TransaccionPort transaccionPort(PlatformTransactionManager transactionManager) {
        return new TransaccionSpring(new TransactionTemplate(transactionManager));
    }

    @Bean
    public ProcesadorUseCase procesadorUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            CamasPort camasPort,
            TransaccionPort transaccionPort,
            EsperaPort esperaPort,
            Clock clock,
            RelojUrgenciaPort relojUrgencia,
            TiemposObjetivo tiemposObjetivo,
            PoliticaCamas politicaCamas) {
        return new ProcesadorSolicitudes(
                urgenciaRepositoryPort,
                camasPort,
                transaccionPort,
                esperaPort,
                clock,
                relojUrgencia,
                tiemposObjetivo,
                politicaCamas);
    }

    @Bean
    public SolicitudUseCase solicitudUseCase(
            UrgenciaRepositoryPort urgenciaRepositoryPort,
            TransaccionPort transaccionPort,
            Clock clock,
            RelojUrgenciaPort relojUrgencia,
            TiemposObjetivo tiemposObjetivo) {
        return new SolicitudServiceImpl(urgenciaRepositoryPort, transaccionPort, clock, relojUrgencia, tiemposObjetivo);
    }

    @Bean
    public MetricasUseCase metricasUseCase(UrgenciaRepositoryPort urgenciaRepositoryPort) {
        return new MetricasServiceImpl(urgenciaRepositoryPort);
    }
}
