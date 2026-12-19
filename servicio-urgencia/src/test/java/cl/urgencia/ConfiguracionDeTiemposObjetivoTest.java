package cl.urgencia;

import static org.assertj.core.api.Assertions.assertThat;

import cl.urgencia.dominio.Categoria;
import cl.urgencia.dominio.TiemposObjetivo;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
class ConfiguracionDeTiemposObjetivoTest {

    private static final Path ARCHIVO_ENTREGADO = Path.of("../05_urgencia/tiempos_objetivo.json");

    @Autowired
    private TiemposObjetivo tiempos;

    @Test
    void coincideConElArchivoEntregado() {
        var entregados = JsonMapper.shared().readTree(ARCHIVO_ENTREGADO).get("objetivo");

        assertThat(entregados.size()).isEqualTo(Categoria.values().length);
        for (var categoria : Categoria.values()) {
            var minutos = entregados.get(categoria.name()).asLong();
            assertThat(tiempos.de(categoria)).as(categoria.name()).isEqualTo(Duration.ofMinutes(minutos));
        }
    }
}
