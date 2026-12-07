package app.taza.repo;
import app.taza.domain.Enums.MembershipRole;
import app.taza.domain.Enums.MembershipStatus;
import app.taza.domain.MembershipEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface MembershipRepository extends JpaRepository<MembershipEntity, UUID> {
    Optional<MembershipEntity> findByBusinessIdAndUserId(UUID businessId, UUID userId);
    List<MembershipEntity> findByUserIdAndStatus(UUID userId, MembershipStatus status);
    List<MembershipEntity> findByBusinessIdOrderByCreatedAtAsc(UUID businessId);
    long countByBusinessIdAndRoleNotAndStatus(UUID businessId, MembershipRole role, MembershipStatus status);
}
