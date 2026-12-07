package app.taza.repo;
import app.taza.domain.InvoiceEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface InvoiceRepository extends JpaRepository<InvoiceEntity, UUID> {
    List<InvoiceEntity> findByBusinessIdOrderByCreatedAtDesc(UUID businessId);
    Optional<InvoiceEntity> findByStripeInvoiceId(String stripeInvoiceId);
}
