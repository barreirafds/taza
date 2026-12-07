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
@Table(name = "wallet_device_registrations")
public class WalletDeviceRegistrationEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID walletPassId;

    @Column(nullable = false, length = 200)
    private String deviceLibraryIdentifier;

    @Column(length = 400)
    private String pushToken;
}
