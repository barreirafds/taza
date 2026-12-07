package app.taza.repo;
import app.taza.domain.PurchaseEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PurchaseRepository extends JpaRepository<PurchaseEntity, UUID> {
    Optional<PurchaseEntity> findByBusinessIdAndIdempotencyKey(UUID businessId, String idempotencyKey);
}
