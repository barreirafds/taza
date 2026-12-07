package app.taza.domain;

import app.taza.common.CreatedEntity;
import app.taza.domain.Enums.WalletProviderType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "wallet_sync_logs")
public class WalletSyncLogEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    private UUID walletPassId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WalletProviderType provider;

    @Column(nullable = false, length = 30)
    private String outcome;

    @Column(length = 400)
    private String message;
}
