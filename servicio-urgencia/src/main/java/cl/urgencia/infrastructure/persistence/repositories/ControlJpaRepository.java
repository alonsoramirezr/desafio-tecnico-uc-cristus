package cl.urgencia.infrastructure.persistence.repositories;

import cl.urgencia.infrastructure.persistence.entities.ControlEntity;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ControlJpaRepository extends JpaRepository<ControlEntity, Short> {

    /** Reserva la fila hasta que termine la transacción (C4). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from ControlEntity c where c.id = :id")
    Optional<ControlEntity> bloquear(short id);

    @Query(value = "select nextval('orden_triage')", nativeQuery = true)
    long nextOrdenTriage();
}
