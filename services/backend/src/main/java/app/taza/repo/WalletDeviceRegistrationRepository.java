package app.taza.repo;
import app.taza.domain.WalletDeviceRegistrationEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface WalletDeviceRegistrationRepository extends JpaRepository<WalletDeviceRegistrationEntity, UUID> {
    Optional<WalletDeviceRegistrationEntity> findByWalletPassIdAndDeviceLibraryIdentifier(UUID walletPassId, String deviceLibraryIdentifier);
    List<WalletDeviceRegistrationEntity> findByWalletPassId(UUID walletPassId);
    List<WalletDeviceRegistrationEntity> findByDeviceLibraryIdentifier(String deviceLibraryIdentifier);
}
