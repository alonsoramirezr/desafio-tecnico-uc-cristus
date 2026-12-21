package cl.urgencia.infrastructure.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/** La documentación de la API se genera de las anotaciones (spec.md, D70). */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentacionApiTest extends PruebaConPostgres {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicaLaDescripcionConLasRutasYSusResumenes() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/eventos'].post.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/cola'].get.summary").isNotEmpty())
                .andExpect(
                        jsonPath("$.paths['/api/v1/asignaciones'].post.summary").isNotEmpty())
                .andExpect(jsonPath("$.paths['/api/v1/metricas'].get.summary").isNotEmpty());
    }

    @Test
    void laPaginaDeSwaggerResponde() throws Exception {
        mockMvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
    }
}
