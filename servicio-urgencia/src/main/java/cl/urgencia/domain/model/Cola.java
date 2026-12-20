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

    /** Entre personas con la misma categoría efectiva. */
    private static final Comparator<Persona> MAYOR_ESPERA = Comparator.comparing(Persona::horaTriage)
            .thenComparing(Persona::categoria) // la más grave según el triage (D16)
            .thenComparing(Persona::horaLlegada)
            .thenComparing(Persona::ordenTriage); // nunca empata

    private static final Comparator<PersonaEnCola> ORDEN_DE_ATENCION =
            Comparator.comparing(PersonaEnCola::categoriaEfectiva).thenComparing(PersonaEnCola::persona, MAYOR_ESPERA);

    public static Cola en(Instant instante, List<Persona> enEspera, TiemposObjetivo tiemposObjetivo) {
        // Primero se calcula la espera y después se ordena: la categoría efectiva depende de ella.
        List<PersonaEnCola> personas = enEspera.stream()
                .map(persona -> PersonaEnCola.en(instante, persona, tiemposObjetivo))
                .sorted(ORDEN_DE_ATENCION)
                .toList();
        return new Cola(instante, personas);
    }
}
