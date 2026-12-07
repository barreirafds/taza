package app.taza.repo;
import app.taza.domain.RewardRedemptionEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface RewardRedemptionRepository extends JpaRepository<RewardRedemptionEntity, UUID> {
    Optional<RewardRedemptionEntity> findByBusinessIdAndIdempotencyKey(UUID businessId, String idempotencyKey);
    Optional<RewardRedemptionEntity> findByRewardId(UUID rewardId);
}
