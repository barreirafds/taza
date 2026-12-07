package app.taza.repo;
import app.taza.domain.CustomerEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface CustomerRepository extends JpaRepository<CustomerEntity, UUID> {
    Optional<CustomerEntity> findByPublicCode(String publicCode);
    Optional<CustomerEntity> findByIdAndBusinessId(UUID id, UUID businessId);
    Optional<CustomerEntity> findByBusinessIdAndEmailIgnoreCase(UUID businessId, String email);
    long countByBusinessIdAndAnonymizedFalse(UUID businessId);
    long countByBusinessIdAndAnonymizedFalseAndEnrolledAtGreaterThanEqual(UUID businessId, Instant enrolledAt);
    @Query("""
        select c from CustomerEntity c
        where c.businessId = :businessId and c.anonymized = false and (
            lower(coalesce(c.email, '')) like :q
            or lower(coalesce(c.firstName, '')) like :q
            or lower(coalesce(c.lastName, '')) like :q
            or c.publicCode = :exact)
        order by c.enrolledAt desc
        """)
    List<CustomerEntity> search(@Param("businessId") UUID businessId, @Param("q") String q, @Param("exact") String exact);
}
