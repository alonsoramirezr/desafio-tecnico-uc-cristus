package cl.camas.servicio;

import java.time.Duration;
import java.util.List;
import java.util.Random;

/**
 * Decide la demora y la falla de cada llamada (FR23 y D47). Primero sigue la secuencia fija, si la hay, y después el
 * azar de la semilla (D49). La secuencia no consume números al azar, así la semilla repite lo mismo con o sin ella.
 */
public class Azar {

    private static final int DIVISOR_RAPIDO = 10;

    private final Random random;
    private final List<PasoSecuencia> secuencia;
    private final Duration demoraMaxima;
    private final double probabilidadFalla;
    private final boolean rapido;
    private int siguientePaso;

    /** Sin semilla, cada inicio da una secuencia distinta. */
    public Azar(
            Long semilla,
            List<PasoSecuencia> secuencia,
            Duration demoraMaxima,
            double probabilidadFalla,
            boolean rapido) {
        this.random = semilla == null ? new Random() : new Random(semilla);
        this.secuencia = List.copyOf(secuencia);
        this.demoraMaxima = demoraMaxima;
        this.probabilidadFalla = probabilidadFalla;
        this.rapido = rapido;
    }

    public synchronized Llamada siguiente() {
        Llamada llamada = siguientePaso < secuencia.size() ? deSecuencia(secuencia.get(siguientePaso++)) : alAzar();
        return rapido ? new Llamada(llamada.demora().dividedBy(DIVISOR_RAPIDO), llamada.falla()) : llamada;
    }

    private Llamada deSecuencia(PasoSecuencia paso) {
        return switch (paso) {
            case EXITO -> new Llamada(Duration.ZERO, false);
            case FALLA -> new Llamada(Duration.ZERO, true);
            case LENTA -> new Llamada(demoraMaxima, false);
        };
    }

    private Llamada alAzar() {
        Duration demora = Duration.ofMillis(random.nextLong(demoraMaxima.toMillis() + 1));
        boolean falla = random.nextDouble() < probabilidadFalla;
        return new Llamada(demora, falla);
    }
}
