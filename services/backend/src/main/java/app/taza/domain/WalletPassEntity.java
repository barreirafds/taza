package app.taza.domain;

import app.taza.common.BaseEntity;
import app.taza.domain.Enums.WalletProviderType;
import app.taza.domain.Enums.WalletSyncStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "wallet_passes")
public class WalletPassEntity extends BaseEntity {

    @Column(nullable = false)
    private UUID businessId;

    @Column(nullable = false)
    private UUID cardId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WalletProviderType provider;

    @Column(nullable = false, unique = true, length = 120)
    private String serialNumber;

    @Column(nullable = false, length = 120)
    private String authenticationToken;

    @Column(length = 200)
    private String externalObjectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private WalletSyncStatus syncStatus;

    private Instant lastSyncedAt;

    @Column(length = 400)
    private String lastError;

    @Column(nullable = false, length = 40)
    private String updatedTag;
}
