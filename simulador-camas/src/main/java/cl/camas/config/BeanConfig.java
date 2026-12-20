package cl.camas.config;

import cl.camas.archivo.AlmacenDeCamas;
import cl.camas.servicio.Azar;
import cl.camas.servicio.SimuladorCamas;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(CamasProperties.class)
public class BeanConfig {

    @Bean
    public SimuladorCamas simuladorCamas(CamasProperties properties) {
        Azar azar = new Azar(
                properties.semilla(),
                properties.secuencia(),
                properties.demoraMaxima(),
                properties.probabilidadFalla(),
                properties.rapido());
        return new SimuladorCamas(
                new AlmacenDeCamas(properties.archivo()), azar, BeanConfig::dormir, properties.boxes());
    }

    private static void dormir(Duration demora) {
        try {
            Thread.sleep(demora);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
