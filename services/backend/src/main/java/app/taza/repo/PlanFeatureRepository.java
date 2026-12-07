package app.taza.repo;
import app.taza.domain.PlanFeatureEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface PlanFeatureRepository extends JpaRepository<PlanFeatureEntity, PlanFeatureEntity.Key> {
    List<PlanFeatureEntity> findByIdPlanId(UUID planId);
}
