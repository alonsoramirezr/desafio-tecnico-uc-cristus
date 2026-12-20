package cl.urgencia.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.domain.model.Categoria;
import cl.urgencia.domain.model.ReglaSaturacion;
import cl.urgencia.domain.model.TiemposObjetivo;
import cl.urgencia.infrastructure.persistence.InMemoryUrgenciaRepository;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
class BeanConfigTest {

    private static final Path ARCHIVO_ENTREGADO = Path.of("../05_urgencia/tiempos_objetivo.json");

    @Autowired
    private TiemposObjetivo tiempos;

    @Autowired
    private ReglaSaturacion saturacion;

    @Test
    void losTiemposObjetivoCoincidenConElArchivoEntregado() {
        JsonNode entregados = JsonMapper.shared().readTree(ARCHIVO_ENTREGADO).get("objetivo");

        assertThat(entregados.size()).isEqualTo(Categoria.values().length);
        for (Categoria categoria : Categoria.values()) {
            long minutos = entregados.get(categoria.name()).asLong();
            assertThat(tiempos.de(categoria)).as(categoria.name()).isEqualTo(Duration.ofMinutes(minutos));
        }
    }

    @Test
    void laSaturacionParteConLosValoresDelEnunciado() {
        assertThat(saturacion).isEqualTo(new ReglaSaturacion(5, Duration.ofMinutes(60)));
    }

    @Test
    void laSaturacionSePuedeConfigurar() {
        conPropiedades("urgencia.saturacion.personas=3", "urgencia.saturacion.pausa=30m")
                .run(context -> assertThat(context.getBean(ReglaSaturacion.class))
                        .isEqualTo(new ReglaSaturacion(3, Duration.ofMinutes(30))));
    }

    @Test
    void conUnaSaturacionInvalidaElServicioNoInicia() {
        conPropiedades("urgencia.saturacion.personas=0")
                .run(context -> assertThat(context).hasFailed());
        conPropiedades("urgencia.saturacion.pausa=-1m")
                .run(context -> assertThat(context).hasFailed());
    }

    private static ApplicationContextRunner conPropiedades(String... propiedades) {
        return new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(BeanConfig.class, InMemoryUrgenciaRepository.class)
                .withPropertyValues(propiedades);
    }
}
