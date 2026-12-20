package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.infrastructure.persistence.entities.EventoEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventoJpaRepository extends JpaRepository<EventoEntity, Long> {

    List<EventoEntity> findByEventIdOrderByOrden(String eventId);

    List<EventoEntity> findByCodigoIsNotNullOrderByOrden();
}
