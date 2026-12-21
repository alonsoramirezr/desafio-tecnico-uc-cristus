package cl.camas.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** La documentación de la API se genera de las anotaciones (spec.md, D70). */
@SpringBootTest(properties = "camas.archivo=${java.io.tmpdir}/camas-${random.uuid}.json")
@AutoConfigureMockMvc
class DocumentacionApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicaLaDescripcionConLasRutasYSusResumenes() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/asignar'].post.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/liberar'].post.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/estado'].get.summary").isNotEmpty());
    }

    @Test
    void laPaginaDeSwaggerResponde() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }
}
