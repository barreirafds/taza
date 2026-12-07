package app.taza.repo;
import app.taza.domain.BusinessEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BusinessRepository extends JpaRepository<BusinessEntity, UUID> {
    Optional<BusinessEntity> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
