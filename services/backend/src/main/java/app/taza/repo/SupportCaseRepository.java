package app.taza.repo;
import app.taza.domain.SupportCaseEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SupportCaseRepository extends JpaRepository<SupportCaseEntity, UUID> {
    List<SupportCaseEntity> findByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    List<SupportCaseEntity> findTop200ByOrderByCreatedAtDesc();
}
