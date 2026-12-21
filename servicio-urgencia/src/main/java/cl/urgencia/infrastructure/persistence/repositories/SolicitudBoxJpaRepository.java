package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.infrastructure.persistence.entities.SolicitudBoxEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SolicitudBoxJpaRepository extends JpaRepository<SolicitudBoxEntity, String> {

    List<SolicitudBoxEntity> findAllByOrderByOrden();
}
