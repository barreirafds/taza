package app.taza.repo;
import app.taza.domain.Enums.ProgramStatus;
import app.taza.domain.LoyaltyProgramEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface LoyaltyProgramRepository extends JpaRepository<LoyaltyProgramEntity, UUID> {
    List<LoyaltyProgramEntity> findByBusinessIdOrderByCreatedAtAsc(UUID businessId);
    Optional<LoyaltyProgramEntity> findByIdAndBusinessId(UUID id, UUID businessId);
    Optional<LoyaltyProgramEntity> findByPublicSlug(String publicSlug);
    long countByBusinessIdAndStatus(UUID businessId, ProgramStatus status);
    List<LoyaltyProgramEntity> findByBusinessIdAndStatusOrderByCreatedAtAsc(UUID businessId, ProgramStatus status);
    boolean existsByPublicSlug(String publicSlug);
}
