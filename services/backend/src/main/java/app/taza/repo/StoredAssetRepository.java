package app.taza.repo;
import app.taza.domain.StoredAssetEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface StoredAssetRepository extends JpaRepository<StoredAssetEntity, UUID> {
    Optional<StoredAssetEntity> findByIdAndBusinessId(UUID id, UUID businessId);
}
