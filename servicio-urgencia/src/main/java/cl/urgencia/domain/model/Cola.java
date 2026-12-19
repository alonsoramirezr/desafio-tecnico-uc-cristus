package cl.urgencia.domain.model;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Las personas en espera en un instante, en el orden en que deben atenderse (FR8).
 *
 * <p>El instante es {@code null} si todavía no hay eventos y no se indicó uno.
 */
public record Cola(Instant instante, List<PersonaEnCola> personas) {

    private static final Comparator<Persona> ORDEN_DE_ATENCION = Comparator.comparing(Persona::categoria)
            .thenComparing(Persona::horaTriage) // el triage más temprano es la mayor espera
            .thenComparing(Persona::horaLlegada)
            .thenComparing(Persona::ordenTriage); // nunca empata

    public static Cola en(Instant instante, List<Persona> enEspera, TiemposObjetivo tiemposObjetivo) {
        List<PersonaEnCola> personas = ordenar(enEspera).stream()
                .map(persona -> PersonaEnCola.en(instante, persona, tiemposObjetivo))
                .toList();
        return new Cola(instante, personas);
    }

    static List<Persona> ordenar(List<Persona> enEspera) {
        return enEspera.stream().sorted(ORDEN_DE_ATENCION).toList();
    }
}
