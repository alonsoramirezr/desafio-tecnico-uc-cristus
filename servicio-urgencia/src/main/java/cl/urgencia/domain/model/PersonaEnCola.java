package cl.urgencia.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/** Una persona en espera, vista en un instante: cuánto lleva, si excedió su objetivo y si escaló (FR7, FR9 y FR10). */
public record PersonaEnCola(
        Persona persona, long esperaMin, boolean excedioObjetivo, Optional<Escalamiento> escalamiento) {

    public static PersonaEnCola en(Instant instante, Persona persona, TiemposObjetivo tiemposObjetivo) {
        // Se compara en minutos completos, igual que como se muestra (D29).
        long esperaMin = Duration.between(persona.horaTriage(), instante).toMinutes();
        long objetivoMin = tiemposObjetivo.de(persona.categoria()).toMinutes();
        Optional<Escalamiento> escalamiento = Escalamiento.evaluar(persona.categoria(), esperaMin, objetivoMin);
        return new PersonaEnCola(persona, esperaMin, esperaMin > objetivoMin, escalamiento);
    }

    /** La categoría a la que subió o, si no escaló, la original. */
    public Categoria categoriaEfectiva() {
        return escalamiento.map(Escalamiento::hacia).orElse(persona.categoria());
    }
}
