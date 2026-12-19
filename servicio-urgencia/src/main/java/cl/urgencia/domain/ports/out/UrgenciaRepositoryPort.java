package cl.urgencia.domain.ports.out;

import cl.urgencia.domain.model.Persona;
import java.util.List;
import java.util.Optional;

public interface UrgenciaRepositoryPort {

    Optional<Persona> findPersona(String pacienteId);

    List<Persona> findEnEspera();

    void save(Persona persona);

    /** Entrega un número mayor en cada llamada. Es el último desempate de la cola (D16). */
    long nextOrdenTriage();
}
