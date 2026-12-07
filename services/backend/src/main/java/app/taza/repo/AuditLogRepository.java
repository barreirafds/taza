package app.taza.repo;
import app.taza.domain.AuditLogEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, UUID> {
    List<AuditLogEntity> findTop200ByOrderByCreatedAtDesc();
    List<AuditLogEntity> findTop200ByBusinessIdOrderByCreatedAtDesc(UUID businessId);
}
