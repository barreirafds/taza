package app.taza.repo;
import app.taza.domain.PlanLimitEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PlanLimitRepository extends JpaRepository<PlanLimitEntity, PlanLimitEntity.Key> {
    List<PlanLimitEntity> findByIdPlanId(UUID planId);
    Optional<PlanLimitEntity> findByIdPlanIdAndIdLimitKey(UUID planId, String limitKey);
}
