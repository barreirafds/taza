package app.taza.repo;
import app.taza.domain.BusinessLocationEntity;
import app.taza.domain.Enums.LocationStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface LocationRepository extends JpaRepository<BusinessLocationEntity, UUID> {
    List<BusinessLocationEntity> findByBusinessIdOrderByCreatedAtAsc(UUID businessId);
    long countByBusinessIdAndStatus(UUID businessId, LocationStatus status);
    Optional<BusinessLocationEntity> findByIdAndBusinessId(UUID id, UUID businessId);
}
