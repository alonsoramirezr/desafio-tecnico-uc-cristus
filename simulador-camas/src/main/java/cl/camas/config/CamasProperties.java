package cl.camas.config;

import cl.camas.servicio.PasoSecuencia;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Configuración del simulador (FR24, FR25, D47 y D49). Sin semilla, cada inicio da una secuencia distinta. */
@ConfigurationProperties("camas")
public record CamasProperties(
        @DefaultValue("8") int boxes,
        Long semilla,
        @DefaultValue List<PasoSecuencia> secuencia,
        @DefaultValue("false") boolean rapido,
        @DefaultValue("6s") Duration demoraMaxima,
        @DefaultValue("0.2") double probabilidadFalla,
        @DefaultValue("datos/camas.json") Path archivo) {}
