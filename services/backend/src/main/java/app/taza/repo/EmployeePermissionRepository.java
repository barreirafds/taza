package app.taza.repo;
import app.taza.domain.EmployeePermissionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface EmployeePermissionRepository extends JpaRepository<EmployeePermissionEntity, UUID> {
    List<EmployeePermissionEntity> findByMembershipId(UUID membershipId);
    Optional<EmployeePermissionEntity> findByMembershipIdAndPermissionKey(UUID membershipId, String permissionKey);
    void deleteByMembershipId(UUID membershipId);
}
