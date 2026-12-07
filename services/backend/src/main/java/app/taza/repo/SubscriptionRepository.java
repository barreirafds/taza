package app.taza.repo;
import app.taza.domain.Enums.SubscriptionStatus;
import app.taza.domain.SubscriptionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, UUID> {
    Optional<SubscriptionEntity> findByBusinessId(UUID businessId);
    Optional<SubscriptionEntity> findByStripeSubscriptionId(String stripeSubscriptionId);
    Optional<SubscriptionEntity> findByStripeCustomerId(String stripeCustomerId);
    List<SubscriptionEntity> findByStatus(SubscriptionStatus status);
}
