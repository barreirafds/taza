package app.taza.repo;
import app.taza.domain.WalletSyncLogEntity;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface WalletSyncLogRepository extends JpaRepository<WalletSyncLogEntity, UUID> {
    List<WalletSyncLogEntity> findTop100ByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    long countByBusinessIdAndCreatedAtGreaterThanEqual(UUID businessId, Instant createdAt);
}
