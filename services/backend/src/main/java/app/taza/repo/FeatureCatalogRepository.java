package app.taza.repo;
import app.taza.domain.FeatureCatalogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
public interface FeatureCatalogRepository extends JpaRepository<FeatureCatalogEntity, String> {}
