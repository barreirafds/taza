package app.taza.repo;
import app.taza.domain.Enums.WalletProviderType;
import app.taza.domain.WalletPassEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface WalletPassRepository extends JpaRepository<WalletPassEntity, UUID> {
    Optional<WalletPassEntity> findByCardIdAndProvider(UUID cardId, WalletProviderType provider);
    Optional<WalletPassEntity> findBySerialNumber(String serialNumber);
    List<WalletPassEntity> findByBusinessId(UUID businessId);
}
