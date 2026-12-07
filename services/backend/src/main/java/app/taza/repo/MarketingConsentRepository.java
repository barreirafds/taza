package app.taza.repo;
import app.taza.domain.Enums.ConsentPurpose;
import app.taza.domain.MarketingConsentEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MarketingConsentRepository extends JpaRepository<MarketingConsentEntity, UUID> {
    Optional<MarketingConsentEntity> findByCustomerIdAndPurpose(UUID customerId, ConsentPurpose purpose);
    List<MarketingConsentEntity> findByCustomerId(UUID customerId);
}
