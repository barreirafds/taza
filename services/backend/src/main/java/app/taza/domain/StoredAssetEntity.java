package app.taza.domain;

import app.taza.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "stored_assets")
public class StoredAssetEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private String originalName;

    @Column(nullable = false, length = 80)
    private String contentType;

    @Column(nullable = false)
    private long byteSize;

    private Integer width;
    private Integer height;

    @Column(nullable = false, length = 400)
    private String storagePath;
}
