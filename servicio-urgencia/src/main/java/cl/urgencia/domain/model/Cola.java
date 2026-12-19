package cl.urgencia.domain.model;

import java.util.Comparator;
import java.util.List;

/** Decide quién sigue (FR8). */
public class Cola {

    private static final Comparator<Persona> ORDEN_DE_ATENCION = Comparator.comparing(Persona::categoria)
            .thenComparing(Persona::horaTriage) // el triage más temprano es la mayor espera
            .thenComparing(Persona::horaLlegada)
            .thenComparing(Persona::ordenTriage); // nunca empata

    private Cola() {}

    public static List<Persona> ordenar(List<Persona> enEspera) {
        return enEspera.stream().sorted(ORDEN_DE_ATENCION).toList();
    }
}
