package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.domain.model.Estado;
import cl.urgencia.infrastructure.persistence.entities.PersonaEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonaJpaRepository extends JpaRepository<PersonaEntity, String> {

    List<PersonaEntity> findByEstado(Estado estado);

    Optional<PersonaEntity> findFirstByEstadoAndBox(Estado estado, String box);
}
