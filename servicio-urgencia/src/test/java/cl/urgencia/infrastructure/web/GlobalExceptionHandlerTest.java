package cl.urgencia.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.urgencia.PruebaConPostgres;
import cl.urgencia.domain.ports.in.EventoUseCase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest extends PruebaConPostgres {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EventoUseCase eventoUseCase;

    @Test
    void unaFallaPropiaNoMuestraDetallesInternos(CapturedOutput log) throws Exception {
        when(eventoUseCase.registrar(any())).thenThrow(new IllegalStateException("detalle interno"));

        mockMvc.perform(post("/api/v1/eventos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"event_id":"EV-1","paciente_id":"PAC-1","tipo":"llegada","fecha_hora":"2026-12-16T06:00"}"""))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(content().string(not(containsString("detalle interno"))));

        assertThat(log).contains("ERROR", "IllegalStateException");
    }
}
