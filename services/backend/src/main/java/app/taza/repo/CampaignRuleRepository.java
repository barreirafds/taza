package app.taza.repo;
import app.taza.domain.CampaignRuleEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CampaignRuleRepository extends JpaRepository<CampaignRuleEntity, UUID> {
    List<CampaignRuleEntity> findByCampaignId(UUID campaignId);
    void deleteByCampaignId(UUID campaignId);
}
