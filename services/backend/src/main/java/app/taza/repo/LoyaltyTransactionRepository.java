package app.taza.repo;
import app.taza.domain.Enums.TransactionType;
import app.taza.domain.LoyaltyTransactionEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface LoyaltyTransactionRepository extends JpaRepository<LoyaltyTransactionEntity, UUID> {
    Optional<LoyaltyTransactionEntity> findByBusinessIdAndIdempotencyKey(UUID businessId, String idempotencyKey);
    List<LoyaltyTransactionEntity> findByPurchaseId(UUID purchaseId);
    List<LoyaltyTransactionEntity> findTop100ByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    List<LoyaltyTransactionEntity> findByCardIdAndBusinessIdOrderByCreatedAtDesc(UUID cardId, UUID businessId);
    List<LoyaltyTransactionEntity> findByCardIdOrderByCreatedAtDesc(UUID cardId);
    @Query("""
        select coalesce(sum(t.stampsDelta), 0) from LoyaltyTransactionEntity t
        where t.cardId = :cardId and t.transactionType = :type
        and t.createdAt >= :start and t.createdAt < :end
        """)
    Long sumStamps(@Param("cardId") UUID cardId, @Param("type") TransactionType type, @Param("start") Instant start, @Param("end") Instant end);
}
