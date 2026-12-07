package app.taza.repo;
import app.taza.domain.SubscriptionPlanEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubscriptionPlanRepository extends JpaRepository<SubscriptionPlanEntity, UUID> {
    Optional<SubscriptionPlanEntity> findByCode(String code);
    List<SubscriptionPlanEntity> findByActiveTrueOrderBySortOrderAsc();
}
