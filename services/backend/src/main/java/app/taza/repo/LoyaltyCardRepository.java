package app.taza.repo;
import app.taza.domain.LoyaltyCardEntity;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface LoyaltyCardRepository extends JpaRepository<LoyaltyCardEntity, UUID> {
    Optional<LoyaltyCardEntity> findByCustomerIdAndProgramId(UUID customerId, UUID programId);
    Optional<LoyaltyCardEntity> findByIdAndBusinessId(UUID id, UUID businessId);
    List<LoyaltyCardEntity> findByBusinessIdAndCustomerId(UUID businessId, UUID customerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from LoyaltyCardEntity c where c.id = :id and c.businessId = :businessId")
    Optional<LoyaltyCardEntity> findForUpdate(@Param("id") UUID id, @Param("businessId") UUID businessId);
}
