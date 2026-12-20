package cl.camas.servicio;

import static org.assertj.core.api.Assertions.assertThat;

import cl.camas.archivo.AlmacenDeCamas;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Las reglas del simulador sin HTTP (FR23, FR25, D18, D22, D23 y D50 a D53). Sin secuencia, nunca falla. */
class SimuladorCamasTest {

    private static final Duration DEMORA = Duration.ofSeconds(6);

    @TempDir
    private Path carpeta;

    private final List<Duration> esperas = new ArrayList<>();

    @Test
    void laMismaClaveDevuelveElMismoBoxSinAsignarOtro() {
        SimuladorCamas simulador = simulador(8);

        ResultadoAsignacion primera = simulador.asignar("PAC-1", "clave-1");
        ResultadoAsignacion repetida = simulador.asignar("PAC-1", "clave-1");

        assertThat(primera).isEqualTo(ResultadoAsignacion.asignado("BOX-1"));
        assertThat(repetida).isEqualTo(primera);
        assertThat(simulador.estado()).containsExactly(new Asignacion("clave-1", "PAC-1", "BOX-1"));
    }

    @Test
    void entregaElBoxLibreDeMenorNumero() {
        SimuladorCamas simulador = simulador(8);
        simulador.asignar("PAC-1", "clave-1");
        simulador.asignar("PAC-2", "clave-2");
        simulador.asignar("PAC-3", "clave-3");

        simulador.liberar("clave-2");

        assertThat(simulador.asignar("PAC-4", "clave-4")).isEqualTo(ResultadoAsignacion.asignado("BOX-2"));
        assertThat(simulador.libres()).isEqualTo(5); // 8 boxes y 3 ocupados
    }

    @Test
    void laMismaClaveEnSimultaneoAsignaUnSoloBox() throws Exception {
        SimuladorCamas simulador = simulador(8);
        List<Callable<ResultadoAsignacion>> pedidos = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            pedidos.add(() -> simulador.asignar("PAC-1", "clave-1"));
        }

        Set<ResultadoAsignacion> resultados;
        try (ExecutorService hilos = Executors.newFixedThreadPool(20)) {
            resultados = hilos.invokeAll(pedidos).stream()
                    .map(SimuladorCamasTest::obtener)
                    .collect(Collectors.toSet());
        }

        assertThat(resultados).containsExactly(ResultadoAsignacion.asignado("BOX-1"));
        assertThat(simulador.estado()).hasSize(1);
    }

    /** Ocho personas piden al mismo instante, muchas veces: nunca dos reciben el mismo box (FR16). */
    @Test
    void pedidosSimultaneosDePersonasDistintasNuncaRepitenBox() throws Exception {
        for (int ronda = 0; ronda < 50; ronda++) {
            SimuladorCamas simulador = new SimuladorCamas(
                    new AlmacenDeCamas(carpeta.resolve("ronda-" + ronda + ".json")), azar(), demora -> {}, 8);
            CyclicBarrier largada = new CyclicBarrier(8);
            List<Callable<ResultadoAsignacion>> pedidos = new ArrayList<>();
            for (int i = 1; i <= 8; i++) {
                String pacienteId = "PAC-" + i;
                pedidos.add(() -> {
                    largada.await();
                    return simulador.asignar(pacienteId, "clave-" + pacienteId);
                });
            }

            try (ExecutorService hilos = Executors.newFixedThreadPool(8)) {
                hilos.invokeAll(pedidos);
            }

            assertThat(simulador.estado())
                    .extracting(Asignacion::box)
                    .as("ronda %d", ronda)
                    .doesNotHaveDuplicates()
                    .hasSize(8);
        }
    }

    @Test
    void trasReiniciarRecuerdaLasClavesAsignadasYLasLiberadas() {
        SimuladorCamas antes = simulador(8);
        antes.asignar("PAC-1", "clave-1");
        antes.asignar("PAC-2", "clave-2");
        antes.liberar("clave-1");

        SimuladorCamas despues = simulador(8);

        assertThat(despues.asignar("PAC-2", "clave-2")).isEqualTo(ResultadoAsignacion.asignado("BOX-2"));
        assertThat(despues.asignar("PAC-1", "clave-1"))
                .isEqualTo(ResultadoAsignacion.de(TipoAsignacion.CLAVE_LIBERADA));
        assertThat(despues.estado()).containsExactly(new Asignacion("clave-2", "PAC-2", "BOX-2"));
    }

    @Test
    void unaFallaNoAsignaPeroTambienDemora() {
        SimuladorCamas simulador = simulador(8, PasoSecuencia.FALLA);

        assertThat(simulador.asignar("PAC-1", "clave-1")).isEqualTo(ResultadoAsignacion.de(TipoAsignacion.FALLA));
        assertThat(simulador.estado()).isEmpty();
        assertThat(esperas).hasSize(1);

        assertThat(simulador.asignar("PAC-1", "clave-1")).isEqualTo(ResultadoAsignacion.asignado("BOX-1"));
    }

    /** El box queda asignado antes de la demora: si el cliente deja de esperar, igual lo tiene (D22). */
    @Test
    void unaRespuestaLentaYaDejoElBoxAsignadoMientrasDemora() {
        List<List<Asignacion>> durante = new ArrayList<>();
        SimuladorCamas[] simulador = new SimuladorCamas[1];
        simulador[0] = new SimuladorCamas(
                almacen(), azar(PasoSecuencia.LENTA), demora -> durante.add(simulador[0].estado()), 8);

        simulador[0].asignar("PAC-1", "clave-1");

        assertThat(durante).containsExactly(List.of(new Asignacion("clave-1", "PAC-1", "BOX-1")));
    }

    @Test
    void liberarDosVecesNoAfectaAOtraPersona() {
        SimuladorCamas simulador = simulador(8);
        simulador.asignar("PAC-1", "clave-1");
        assertThat(simulador.liberar("clave-1")).isEqualTo(ResultadoLiberacion.liberado("BOX-1"));

        simulador.asignar("PAC-2", "clave-2"); // recibe BOX-1
        assertThat(simulador.liberar("clave-1")).isEqualTo(ResultadoLiberacion.liberado(null));

        assertThat(simulador.estado()).containsExactly(new Asignacion("clave-2", "PAC-2", "BOX-1"));
    }

    @Test
    void liberarUnaClaveNuncaVistaLaAnula() {
        SimuladorCamas simulador = simulador(8);

        assertThat(simulador.liberar("clave-1")).isEqualTo(ResultadoLiberacion.liberado(null));
        assertThat(simulador.asignar("PAC-1", "clave-1"))
                .isEqualTo(ResultadoAsignacion.de(TipoAsignacion.CLAVE_LIBERADA));
        assertThat(simulador.estado()).isEmpty();
    }

    @Test
    void unaLiberacionQueFallaNoLiberaNiAnula() {
        SimuladorCamas simulador = simulador(8, PasoSecuencia.EXITO, PasoSecuencia.FALLA);
        simulador.asignar("PAC-1", "clave-1");

        assertThat(simulador.liberar("clave-1")).isEqualTo(ResultadoLiberacion.fallida());
        assertThat(simulador.asignar("PAC-1", "clave-1")).isEqualTo(ResultadoAsignacion.asignado("BOX-1"));
    }

    @Test
    void sinBoxesLibresNoAsigna() {
        SimuladorCamas simulador = simulador(2);
        simulador.asignar("PAC-1", "clave-1");
        simulador.asignar("PAC-2", "clave-2");

        assertThat(simulador.asignar("PAC-3", "clave-3")).isEqualTo(ResultadoAsignacion.de(TipoAsignacion.SIN_BOXES));
        assertThat(simulador.estado()).hasSize(2);
    }

    @Test
    void unaClaveDeOtraPersonaSeRechazaPeroUnaPersonaPuedeTenerDosClaves() {
        SimuladorCamas simulador = simulador(8);
        simulador.asignar("PAC-1", "clave-1");

        assertThat(simulador.asignar("PAC-2", "clave-1"))
                .isEqualTo(ResultadoAsignacion.de(TipoAsignacion.CLAVE_DE_OTRA_PERSONA));
        assertThat(simulador.asignar("PAC-1", "clave-otra")).isEqualTo(ResultadoAsignacion.asignado("BOX-2"));
    }

    @Test
    void elArchivoSeReemplazaSinDejarTemporales() throws Exception {
        SimuladorCamas simulador = simulador(8);
        simulador.asignar("PAC-1", "clave-1");
        simulador.asignar("PAC-2", "clave-2");

        try (Stream<Path> archivos = Files.list(carpeta)) {
            assertThat(archivos.map(archivo -> archivo.getFileName().toString()))
                    .containsExactly("camas.json");
        }
    }

    private SimuladorCamas simulador(int boxes, PasoSecuencia... secuencia) {
        return new SimuladorCamas(almacen(), azar(secuencia), esperas::add, boxes);
    }

    private AlmacenDeCamas almacen() {
        return new AlmacenDeCamas(carpeta.resolve("camas.json"));
    }

    /** Tras la secuencia, nunca falla. */
    private static Azar azar(PasoSecuencia... secuencia) {
        return new Azar(1L, List.of(secuencia), DEMORA, 0.0, false);
    }

    private static ResultadoAsignacion obtener(Future<ResultadoAsignacion> futuro) {
        try {
            return futuro.get();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
