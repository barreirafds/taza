package app.taza.repo;
import app.taza.domain.BillingEventEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BillingEventRepository extends JpaRepository<BillingEventEntity, UUID> {
    Optional<BillingEventEntity> findByStripeEventId(String stripeEventId);
}
