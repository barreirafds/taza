package app.taza.repo;
import app.taza.domain.ReferralEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ReferralRepository extends JpaRepository<ReferralEntity, UUID> {}
