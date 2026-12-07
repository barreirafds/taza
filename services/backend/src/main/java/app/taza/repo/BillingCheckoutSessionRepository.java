package app.taza.repo;
import app.taza.domain.BillingCheckoutSessionEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BillingCheckoutSessionRepository extends JpaRepository<BillingCheckoutSessionEntity, UUID> {
    Optional<BillingCheckoutSessionEntity> findByIdAndBusinessId(UUID id, UUID businessId);
    Optional<BillingCheckoutSessionEntity> findByStripeSessionId(String stripeSessionId);
}
