package app.taza.domain;

import app.taza.common.CreatedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
@Table(name = "purchases")
public class PurchaseEntity extends CreatedEntity {

    @Column(nullable = false)
    private UUID businessId;

    private UUID locationId;

    @Column(nullable = false)
    private UUID customerId;

    @Column(nullable = false)
    private UUID programId;

    @Column(nullable = false)
    private UUID employeeUserId;

    @Column(nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 120)
    private String idempotencyKey;

    @Column(nullable = false)
    private boolean eligible;

    @Column(length = 80)
    private String rejectionReason;

    @Column(nullable = false)
    private Instant purchasedAt;
}
