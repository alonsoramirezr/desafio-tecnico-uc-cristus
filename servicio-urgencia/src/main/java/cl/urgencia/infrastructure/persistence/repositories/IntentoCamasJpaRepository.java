package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.infrastructure.persistence.entities.IntentoCamasEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IntentoCamasJpaRepository extends JpaRepository<IntentoCamasEntity, Long> {

    List<IntentoCamasEntity> findAllByOrderById();
}
