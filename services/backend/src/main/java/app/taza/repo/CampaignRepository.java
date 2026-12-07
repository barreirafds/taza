package app.taza.repo;
import app.taza.domain.CampaignEntity;
import app.taza.domain.Enums.CampaignStatus;
import app.taza.domain.Enums.CampaignType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CampaignRepository extends JpaRepository<CampaignEntity, UUID> {
    List<CampaignEntity> findByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    Optional<CampaignEntity> findByIdAndBusinessId(UUID id, UUID businessId);
    List<CampaignEntity> findByBusinessIdAndStatus(UUID businessId, CampaignStatus status);
    List<CampaignEntity> findByBusinessIdAndCampaignTypeAndStatus(UUID businessId, CampaignType type, CampaignStatus status);
}
