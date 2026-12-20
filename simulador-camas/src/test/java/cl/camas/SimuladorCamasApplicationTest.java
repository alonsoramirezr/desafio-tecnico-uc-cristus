package cl.camas;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "camas.archivo=${java.io.tmpdir}/camas-${random.uuid}.json")
class SimuladorCamasApplicationTest {

    @Test
    void inicia() {}
}
