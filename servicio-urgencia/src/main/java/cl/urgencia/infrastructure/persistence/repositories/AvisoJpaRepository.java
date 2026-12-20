package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.infrastructure.persistence.entities.AvisoEntity;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AvisoJpaRepository extends JpaRepository<AvisoEntity, Long> {

    List<AvisoEntity> findByIdGreaterThanOrderById(long id);

    @Query("select coalesce(max(a.id), 0) from AvisoEntity a")
    long findUltimoId();
}
