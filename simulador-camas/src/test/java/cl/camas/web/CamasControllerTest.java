package cl.camas.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.camas.servicio.Asignacion;
import cl.camas.servicio.ResultadoAsignacion;
import cl.camas.servicio.ResultadoLiberacion;
import cl.camas.servicio.SimuladorCamas;
import cl.camas.servicio.TipoAsignacion;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** El contrato HTTP del simulador (FR23 y FR25). Las reglas se prueban en SimuladorCamasTest. */
@WebMvcTest(CamasController.class)
class CamasControllerTest {

    private static final String PEDIDO = """
            {"paciente_id": "PAC-201", "clave": "una-clave-por-paciente"}""";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SimuladorCamas simuladorCamas;

    @Test
    void asignarDevuelveLaPersonaYSuBox() throws Exception {
        when(simuladorCamas.asignar("PAC-201", "una-clave-por-paciente"))
                .thenReturn(ResultadoAsignacion.asignado("BOX-3"));

        asignar(PEDIDO).andExpect(status().isOk()).andExpect(content().json("""
                        {"paciente_id": "PAC-201", "box": "BOX-3"}""", JsonCompareMode.STRICT));
    }

    @Test
    void cadaResultadoTieneSuCodigo() throws Exception {
        esperarError(TipoAsignacion.FALLA, 503, "CAMAS_NO_DISPONIBLE");
        esperarError(TipoAsignacion.SIN_BOXES, 409, "SIN_BOXES");
        esperarError(TipoAsignacion.CLAVE_LIBERADA, 409, "CLAVE_LIBERADA");
        esperarError(TipoAsignacion.CLAVE_DE_OTRA_PERSONA, 422, "CLAVE_DE_OTRA_PERSONA");
    }

    @Test
    void liberarDevuelveElBoxLiberadoOVacio() throws Exception {
        when(simuladorCamas.liberar("clave-1")).thenReturn(ResultadoLiberacion.liberado("BOX-1"));
        when(simuladorCamas.liberar("clave-2")).thenReturn(ResultadoLiberacion.liberado(null));
        when(simuladorCamas.liberar("clave-3")).thenReturn(ResultadoLiberacion.fallida());

        liberar("clave-1").andExpect(status().isOk()).andExpect(content().json("""
                        {"clave": "clave-1", "box": "BOX-1"}""", JsonCompareMode.STRICT));
        liberar("clave-2").andExpect(status().isOk()).andExpect(content().json("""
                        {"clave": "clave-2", "box": null}""", JsonCompareMode.STRICT));
        liberar("clave-3").andExpect(status().isServiceUnavailable());
    }

    @Test
    void estadoListaLasAsignacionesYLosLibres() throws Exception {
        when(simuladorCamas.estado()).thenReturn(List.of(new Asignacion("clave-1", "PAC-1", "BOX-1")));
        when(simuladorCamas.libres()).thenReturn(7);

        mockMvc.perform(get("/estado"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"asignaciones": [{"paciente_id": "PAC-1", "box": "BOX-1", "clave": "clave-1"}],
                         "libres": 7}""", JsonCompareMode.STRICT));
    }

    @Test
    void datosInvalidosSeRechazanSinLlamarAlSimulador() throws Exception {
        asignar("""
                        {"paciente_id": "PAC 201", "clave": "c"}""").andExpect(status().isBadRequest()).andExpect(content().json("""
                        {"motivo": "paciente_id debe tener de 1 a 50 letras, números o guiones", "codigo": "DATO_INVALIDO"}""", JsonCompareMode.STRICT));
        asignar("""
                        {"paciente_id": "PAC-201"}""").andExpect(status().isBadRequest());
        asignar("no es json")
                .andExpect(status().isBadRequest())
                .andExpect(content().json("""
                        {"codigo": "JSON_INVALIDO"}"""));
    }

    private void esperarError(TipoAsignacion tipo, int status, String codigo) throws Exception {
        when(simuladorCamas.asignar("PAC-201", "una-clave-por-paciente")).thenReturn(ResultadoAsignacion.de(tipo));
        asignar(PEDIDO).andExpect(status().is(status)).andExpect(content().json("{\"codigo\": \"" + codigo + "\"}"));
    }

    private ResultActions asignar(String cuerpo) throws Exception {
        return mockMvc.perform(
                post("/asignar").contentType(MediaType.APPLICATION_JSON).content(cuerpo));
    }

    private ResultActions liberar(String clave) throws Exception {
        return mockMvc.perform(
                post("/liberar").contentType(MediaType.APPLICATION_JSON).content("{\"clave\": \"" + clave + "\"}"));
    }
}
